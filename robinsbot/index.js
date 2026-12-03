// robinsbot - a small Minecraft bot. All settings come from environment variables
// (the GitHub workflow fills them from the panel / "Run workflow" form; the password comes from the BOT_PASSWORD secret).
const mineflayer = require('mineflayer')

const env = (k, d) => (process.env[k] !== undefined && process.env[k] !== '' ? process.env[k] : d)
const HOST = env('MC_HOST', '')
const PORT = parseInt(env('MC_PORT', '25565'), 10)
const NAME = env('BOT_NAME', 'robinsbot')
const VERSION = env('MC_VERSION', '') || false          // false = auto detect
const PASSWORD = env('BOT_PASSWORD', '')                // used for /register and /login
const AUTH = env('MC_AUTH', 'offline')                  // offline (cracked servers) or microsoft
const ANTI_AFK = env('ANTI_AFK', 'true') === 'true'
const JOIN_MSG = env('JOIN_MESSAGE', '')
const OWNERS = env('OWNERS', '').split(',').map(s => s.trim().toLowerCase()).filter(Boolean)
const RUN_MINUTES = parseInt(env('RUN_MINUTES', '345'), 10)

if (!PASSWORD) console.log('NOTE: BOT_PASSWORD secret is empty. Servers with /login or /register will kick the bot. Set it in the app (Save password).')
if (!HOST) { console.error('MC_HOST is empty: give the server IP in the panel / workflow form'); process.exit(1) }

const started = Date.now()
let bot, stopping = false, attempts = 0, afkTimer, statusTimer, joinedAt = 0, shortFails = 0, lastKick = ''

const log = (...a) => console.log(new Date().toISOString().slice(11, 19), ...a)

function connect() {
  attempts++
  log(`connecting ${NAME} -> ${HOST}:${PORT} (version ${VERSION || 'auto'}, auth ${AUTH}) attempt ${attempts}`)
  bot = mineflayer.createBot({ host: HOST, port: PORT, username: NAME, version: VERSION, auth: AUTH, hideErrors: false })

  let loggedIn = false
  const sendLogin = () => {
    if (!PASSWORD) return
    bot.chat(`/login ${PASSWORD}`)
  }

  bot.once('spawn', () => {
    attempts = 0
    joinedAt = Date.now()
    log('joined the server as', bot.username)
    if (JOIN_MSG) setTimeout(() => bot.chat(JOIN_MSG), 3000)
    clearInterval(afkTimer)
    if (ANTI_AFK) {
      afkTimer = setInterval(() => {
        if (!bot || !bot.entity) return
        const yaw = bot.entity.yaw + (Math.random() - 0.5)
        bot.look(yaw, (Math.random() - 0.5) * 0.5, true)
        bot.setControlState('jump', true)
        setTimeout(() => bot && bot.setControlState('jump', false), 250)
        if (Math.random() < 0.4) {
          bot.swingArm('right')
        }
      }, 20000)
    }
  })

  // auth plugins (AuthMe & co) ask for /register or /login in chat
  bot.on('messagestr', (msg) => {
    const m = msg.toLowerCase()
    log('[chat]', msg)
    if (!PASSWORD || loggedIn) return
    if (m.includes('/register') || m.includes('/reg ')) { bot.chat(`/register ${PASSWORD} ${PASSWORD}`); log('sent /register') }
    else if (m.includes('/login') || m.includes('/l ') || m.includes('please login') || m.includes('please log in') || m.includes('log in with')) { bot.chat(`/login ${PASSWORD}`); log('sent /login') }
    else if (m.includes('successfully logged') || m.includes('successful login') || m.includes('registered successfully') || m.includes('logged in') || m.includes('successfully registered')) { loggedIn = true; log('login accepted') }
  })

  // owner commands by whisper: !say <text>, !jump, !quit
  bot.on('whisper', (user, message) => {
    if (!OWNERS.includes(String(user).toLowerCase())) return
    const [cmd, ...rest] = message.trim().split(' ')
    if (cmd === '!say') bot.chat(rest.join(' '))
    else if (cmd === '!jump') { bot.setControlState('jump', true); setTimeout(() => bot.setControlState('jump', false), 300) }
    else if (cmd === '!quit') { stopping = true; bot.quit() }
  })

  bot.on('kicked', (reason) => {
    lastKick = typeof reason === 'string' ? reason : JSON.stringify(reason)
    log('KICKED:', lastKick)
    const k = lastKick.toLowerCase()
    if (!PASSWORD && (k.includes('login') || k.includes('register') || k.includes('log in') || k.includes('authenticat'))) {
      log('=> the server wants a login but BOT_PASSWORD is empty. Save the password in the app, then press Start.')
    }
    if (k.includes('banned')) { log('=> banned on this server, giving up'); stopping = true }
  })
  bot.on('error', (err) => log('error:', err && err.message ? err.message : err))
  bot.on('end', (reason) => {
    clearInterval(afkTimer)
    log('disconnected:', reason)
    if (stopping) return process.exit(0)
    // joined and was thrown out within a minute: wait longer each time so the server does not see a join/leave spam
    if (joinedAt && Date.now() - joinedAt < 60000) shortFails++; else shortFails = 0
    joinedAt = 0
    const wait = shortFails > 0 ? Math.min(300, 20 * Math.pow(2, shortFails - 1)) : Math.min(60, 5 * attempts)
    log(`reconnecting in ${wait}s` + (lastKick ? ` (last kick: ${lastKick.slice(0, 120)})` : ''))
    setTimeout(connect, wait * 1000)
  })
}

// stop cleanly before the runner's time limit so the workflow can start the next run
setInterval(() => {
  if ((Date.now() - started) / 60000 >= RUN_MINUTES) {
    log('time limit reached, leaving so the workflow can restart me')
    stopping = true
    try { bot.quit() } catch (e) {}
    setTimeout(() => process.exit(0), 3000)
  }
}, 15000)

statusTimer = setInterval(() => {
  if (bot && bot.entity) log(`alive: ${bot.players ? Object.keys(bot.players).length : '?'} players, hp ${bot.health}`)
}, 300000)

process.on('SIGTERM', () => { stopping = true; try { bot.quit() } catch (e) {} setTimeout(() => process.exit(0), 1000) })
connect()
