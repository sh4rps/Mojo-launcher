#!/bin/sh
# builds panel/seal.js (run from anywhere); needs node + npm
set -e
cd "$(dirname "$0")/seal"
npm install --no-audit --no-fund
node test.js
npx esbuild entry.js --bundle --minify --format=iife --global-name=Seal --platform=browser --outfile=../seal.js
