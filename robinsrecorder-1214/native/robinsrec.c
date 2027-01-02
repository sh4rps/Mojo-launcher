/*
 * Robin's Recorder native encoder (Android arm64).
 *
 * Small JNI library around Android's NDK MediaCodec (AMediaCodec) + MediaMuxer
 * (AMediaMuxer). It converts an RGBA frame (from glReadPixels) into YUV420 and
 * feeds the phone's hardware H.264 encoder, muxing directly into an MP4 file.
 * No FFmpeg, no software encoder, no Java-side frame copies.
 */
#include <jni.h>
#include <android/log.h>
#include <media/NdkMediaCodec.h>
#include <media/NdkMediaFormat.h>
#include <media/NdkMediaMuxer.h>
#include <errno.h>
#include <fcntl.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>

#define TAG "RobinsRec"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

typedef struct {
    AMediaCodec *codec;
    AMediaMuxer *muxer;
    int fd;
    int width;
    int height;
    int fps;
    int bitrate;
    int colorFormat;
    int codecStarted;
    int muxerStarted;
    int videoTrack;
    int framesQueued;
    int framesWritten;
    int failed;
    int64_t lastPtsUs;
    uint8_t *nv12;
    size_t nv12Size;
} Recorder;

static int64_t now_us(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (int64_t) ts.tv_sec * 1000000LL + ts.tv_nsec / 1000;
}

static void throw_java(JNIEnv *env, const char *msg) {
    jclass cls = (*env)->FindClass(env, "java/lang/IllegalStateException");
    if (cls != NULL) (*env)->ThrowNew(env, cls, msg);
}

/* Convert RGBA (bottom-up rows, like glReadPixels) to YUV420, flipping to top-down. */
static void rgba_to_yuv(const uint8_t *rgba, uint8_t *dst, int w, int h, int planar) {
    uint8_t *yPlane = dst;
    uint8_t *uvPlane = dst + (size_t) w * h;
    if (planar) {
        uint8_t *uPlane = uvPlane;
        uint8_t *vPlane = uvPlane + (size_t) (w / 2) * (h / 2);
        for (int y = 0; y < h; y++) {
            const uint8_t *row = rgba + (size_t) (h - 1 - y) * (size_t) w * 4;
            uint8_t *yRow = yPlane + (size_t) y * w;
            for (int x = 0; x < w; x++) {
                int r = row[x * 4];
                int g = row[x * 4 + 1];
                int b = row[x * 4 + 2];
                yRow[x] = (uint8_t) (((66 * r + 129 * g + 25 * b + 128) >> 8) + 16);
                if ((y & 1) == 0 && (x & 1) == 0) {
                    size_t idx = (size_t) (y / 2) * (size_t) (w / 2) + (size_t) (x / 2);
                    uPlane[idx] = (uint8_t) (((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128);
                    vPlane[idx] = (uint8_t) (((112 * r - 94 * g - 18 * b + 128) >> 8) + 128);
                }
            }
        }
    } else {
        for (int y = 0; y < h; y++) {
            const uint8_t *row = rgba + (size_t) (h - 1 - y) * (size_t) w * 4;
            uint8_t *yRow = yPlane + (size_t) y * w;
            uint8_t *uvRow = ((y & 1) == 0) ? (uvPlane + (size_t) (y / 2) * w) : NULL;
            for (int x = 0; x < w; x++) {
                int r = row[x * 4];
                int g = row[x * 4 + 1];
                int b = row[x * 4 + 2];
                yRow[x] = (uint8_t) (((66 * r + 129 * g + 25 * b + 128) >> 8) + 16);
                if (uvRow != NULL && (x & 1) == 0) {
                    uvRow[x] = (uint8_t) (((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128);
                    uvRow[x + 1] = (uint8_t) (((112 * r - 94 * g - 18 * b + 128) >> 8) + 128);
                }
            }
        }
    }
}

/* Drain ready encoder output buffers into the MP4 muxer.
 * untilEos=0: non-blocking drain; waitUs is the dequeue timeout for the first try.
 * untilEos=1: keep waiting (up to ~4 s) until the EOS buffer appears. */
static void drain_output(Recorder *r, int waitUs, int untilEos) {
    AMediaCodecBufferInfo info;
    int64_t deadline = now_us() + 4000000LL;
    for (;;) {
        ssize_t idx = AMediaCodec_dequeueOutputBuffer(r->codec, &info, waitUs);
        if (idx == AMEDIACODEC_INFO_OUTPUT_FORMAT_CHANGED) {
            AMediaFormat *ofmt = AMediaCodec_getOutputFormat(r->codec);
            if (ofmt != NULL) {
                if (!r->muxerStarted) {
                    r->videoTrack = (int) AMediaMuxer_addTrack(r->muxer, ofmt);
                    if (r->videoTrack >= 0) {
                        if (AMediaMuxer_start(r->muxer) == AMEDIA_OK) {
                            r->muxerStarted = 1;
                        } else {
                            LOGE("muxer start failed");
                        }
                    } else {
                        LOGE("muxer addTrack failed");
                    }
                }
                AMediaFormat_delete(ofmt);
            }
            if (!untilEos) waitUs = 0;
            continue;
        }
        if (idx == AMEDIACODEC_INFO_OUTPUT_BUFFERS_CHANGED) {
            if (!untilEos) return;
            continue;
        }
        if (idx == AMEDIACODEC_INFO_TRY_AGAIN_LATER) {
            if (!untilEos) return;
            if (now_us() >= deadline) return;
            waitUs = 10000;
            continue;
        }
        if (idx < 0) {
            if (!untilEos) return;
            if (now_us() >= deadline) return;
            continue;
        }
        size_t outSize = 0;
        uint8_t *buf = AMediaCodec_getOutputBuffer(r->codec, (size_t) idx, &outSize);
        int isEos = (info.flags & AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM) != 0;
        int isConfig = (info.flags & AMEDIACODEC_BUFFER_FLAG_CODEC_CONFIG) != 0;
        if (buf != NULL && info.size > 0 && !isConfig && r->muxerStarted) {
            media_status_t st = AMediaMuxer_writeSampleData(r->muxer, (size_t) r->videoTrack, buf, &info);
            if (st != AMEDIA_OK) {
                LOGE("writeSampleData failed: %d", (int) st);
            } else {
                r->framesWritten++;
            }
        }
        AMediaCodec_releaseOutputBuffer(r->codec, (size_t) idx, 0);
        if (isEos) return;
        if (!untilEos) waitUs = 0;
    }
}

static void release_recorder(Recorder *r) {
    if (r == NULL) return;
    if (r->muxer != NULL) {
        if (r->muxerStarted) AMediaMuxer_stop(r->muxer);
        AMediaMuxer_delete(r->muxer);
    }
    if (r->codec != NULL) {
        if (r->codecStarted) AMediaCodec_stop(r->codec);
        AMediaCodec_delete(r->codec);
    }
    if (r->fd >= 0) close(r->fd);
    free(r->nv12);
    free(r);
}

JNIEXPORT jlong JNICALL
Java_dev_robin_robinsrec_NativeRecorder_nativeCreate(JNIEnv *env, jclass cls,
        jint width, jint height, jint fps, jint bitrate, jstring jpath) {
    (void) cls;
    if (width <= 0 || height <= 0 || (width & 1) || (height & 1)) {
        throw_java(env, "Bad video size");
        return 0;
    }
    if (jpath == NULL) {
        throw_java(env, "Missing output path");
        return 0;
    }
    const char *path = (*env)->GetStringUTFChars(env, jpath, NULL);
    if (path == NULL) return 0;

    Recorder *r = (Recorder *) calloc(1, sizeof(Recorder));
    if (r == NULL) {
        (*env)->ReleaseStringUTFChars(env, jpath, path);
        throw_java(env, "Out of memory");
        return 0;
    }
    r->width = width;
    r->height = height;
    r->fps = fps;
    r->bitrate = bitrate;
    r->videoTrack = -1;
    r->lastPtsUs = -1;

    r->fd = open(path, O_RDWR | O_CREAT | O_TRUNC, 0644);
    (*env)->ReleaseStringUTFChars(env, jpath, path);
    if (r->fd < 0) {
        char msg[160];
        snprintf(msg, sizeof(msg), "Cannot create output file: %s", strerror(errno));
        free(r);
        throw_java(env, msg);
        return 0;
    }

    r->muxer = AMediaMuxer_new(r->fd, AMEDIAMUXER_OUTPUT_FORMAT_MPEG_4);
    if (r->muxer == NULL) {
        release_recorder(r);
        throw_java(env, "Cannot create MP4 muxer");
        return 0;
    }

    /* Prefer NV12 semi-planar, then I420 planar, then flexible YUV.
     * First try with tuning options (CBR, operating rate, realtime priority); if the
     * device rejects that, try again with only the required keys. */
    int formats[3] = {21, 19, 0x7F420888};
    media_status_t cfg = AMEDIA_ERROR_UNKNOWN;
    for (int pass = 0; pass < 2 && cfg != AMEDIA_OK; pass++) {
        for (int i = 0; i < 3; i++) {
            AMediaCodec *codec = AMediaCodec_createEncoderByType("video/avc");
            if (codec == NULL) {
                cfg = AMEDIA_ERROR_UNSUPPORTED;
                break;
            }
            AMediaFormat *fmt = AMediaFormat_new();
            if (fmt == NULL) {
                AMediaCodec_delete(codec);
                break;
            }
            AMediaFormat_setString(fmt, AMEDIAFORMAT_KEY_MIME, "video/avc");
            AMediaFormat_setInt32(fmt, AMEDIAFORMAT_KEY_WIDTH, width);
            AMediaFormat_setInt32(fmt, AMEDIAFORMAT_KEY_HEIGHT, height);
            AMediaFormat_setInt32(fmt, AMEDIAFORMAT_KEY_COLOR_FORMAT, formats[i]);
            AMediaFormat_setInt32(fmt, AMEDIAFORMAT_KEY_BIT_RATE, bitrate);
            AMediaFormat_setInt32(fmt, AMEDIAFORMAT_KEY_FRAME_RATE, fps);
            AMediaFormat_setInt32(fmt, AMEDIAFORMAT_KEY_I_FRAME_INTERVAL, 1);
            if (pass == 0) {
                AMediaFormat_setInt32(fmt, "bitrate-mode", 2); /* CBR */
                AMediaFormat_setInt32(fmt, "operating-rate", fps);
                AMediaFormat_setInt32(fmt, "priority", 0);
            }
            cfg = AMediaCodec_configure(codec, fmt, NULL, NULL, AMEDIACODEC_CONFIGURE_FLAG_ENCODE);
            AMediaFormat_delete(fmt);
            if (cfg == AMEDIA_OK) {
                r->codec = codec;
                r->colorFormat = formats[i];
                break;
            }
            LOGE("configure failed (pass %d, color format %d): %d", pass, formats[i], (int) cfg);
            AMediaCodec_delete(codec);
        }
    }
    if (r->codec == NULL) {
        release_recorder(r);
        throw_java(env, "Hardware encoder rejected this size/FPS");
        return 0;
    }

    if (AMediaCodec_start(r->codec) != AMEDIA_OK) {
        release_recorder(r);
        throw_java(env, "Hardware encoder failed to start");
        return 0;
    }
    r->codecStarted = 1;

    r->nv12Size = (size_t) width * (size_t) height * 3 / 2;
    r->nv12 = (uint8_t *) malloc(r->nv12Size);
    if (r->nv12 == NULL) {
        release_recorder(r);
        throw_java(env, "Out of memory");
        return 0;
    }
    LOGI("encoder ready: %dx%d @ %d fps, %d bps, color format %d", width, height, fps, bitrate, r->colorFormat);
    return (jlong) (intptr_t) r;
}

JNIEXPORT jint JNICALL
Java_dev_robin_robinsrec_NativeRecorder_nativeEncode(JNIEnv *env, jclass cls,
        jlong handle, jobject buffer, jlong ptsUs) {
    (void) cls;
    Recorder *r = (Recorder *) (intptr_t) handle;
    if (r == NULL || r->failed || !r->codecStarted) return -1;
    uint8_t *rgba = (uint8_t *) (*env)->GetDirectBufferAddress(env, buffer);
    if (rgba == NULL) return -2;
    if (ptsUs < 0) ptsUs = 0;
    if (r->lastPtsUs >= 0 && ptsUs <= r->lastPtsUs) ptsUs = r->lastPtsUs + 1;

    drain_output(r, 0, 0);

    ssize_t idx = AMediaCodec_dequeueInputBuffer(r->codec, 0);
    if (idx < 0) {
        /* Encoder is busy right now. Drop this frame; the game keeps running smoothly. */
        return 0;
    }
    size_t inSize = 0;
    uint8_t *in = AMediaCodec_getInputBuffer(r->codec, (size_t) idx, &inSize);
    if (in == NULL || inSize < r->nv12Size) {
        LOGE("input buffer too small: got %zu need %zu", inSize, r->nv12Size);
        /* Queue an empty frame so the buffer does not leak; mark the session failed. */
        AMediaCodec_queueInputBuffer(r->codec, (size_t) idx, 0, 0, (uint64_t) ptsUs, 0);
        r->failed = 1;
        return -3;
    }
    rgba_to_yuv(rgba, in, r->width, r->height, r->colorFormat == 19);
    media_status_t st = AMediaCodec_queueInputBuffer(r->codec, (size_t) idx, 0, r->nv12Size,
            (uint64_t) ptsUs, 0);
    if (st != AMEDIA_OK) {
        LOGE("queueInputBuffer failed: %d", (int) st);
        r->failed = 1;
        return -4;
    }
    r->lastPtsUs = ptsUs;
    r->framesQueued++;
    return 1;
}

JNIEXPORT jint JNICALL
Java_dev_robin_robinsrec_NativeRecorder_nativeStop(JNIEnv *env, jclass cls, jlong handle) {
    (void) env;
    (void) cls;
    Recorder *r = (Recorder *) (intptr_t) handle;
    if (r == NULL) return -1;

    if (!r->failed && r->codecStarted && r->framesQueued > 0) {
        for (int tries = 0; tries < 100; tries++) {
            ssize_t idx = AMediaCodec_dequeueInputBuffer(r->codec, 5000);
            if (idx >= 0) {
                AMediaCodec_queueInputBuffer(r->codec, (size_t) idx, 0, 0,
                        (uint64_t) (r->lastPtsUs + 33333), AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM);
                break;
            }
            drain_output(r, 0, 0);
        }
        drain_output(r, 0, 1);
    }

    int result;
    if (!r->failed && r->framesWritten > 0) result = 0;
    else if (r->framesQueued == 0) result = -3;
    else result = -2;
    LOGI("stopped: queued=%d written=%d result=%d failed=%d", r->framesQueued, r->framesWritten, result, r->failed);
    release_recorder(r);
    return result;
}
