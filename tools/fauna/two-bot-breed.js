// Two clients join the same server and feed the same pigs. Run from the
// repository root with NODE_PATH pointing at a checkout that has mineflayer.
// See tools/fauna/README.md for the server fixture and the current blocker.
const mineflayer = require('mineflayer')

const PORT = +(process.env.PORT || 25570)
const VERSION = process.env.VERSION || '1.21.4'
const log = (...a) => console.log(Date.now(), ...a)
const sleep = ms => new Promise(r => setTimeout(r, ms))

function start(name) {
  const bot = mineflayer.createBot({
    host: process.env.HOST || '127.0.0.1',
    port: PORT,
    username: name,
    auth: 'offline',
    version: VERSION
  })
  bot.on('login', () => log(name, 'LOGIN', bot.version))
  bot.on('spawn', async () => {
    log(name, 'SPAWN')
    await sleep(9000)
    for (let round = 0; round < 3; round++) {
      const pigs = Object.values(bot.entities).filter(e => e.name === 'pig')
      log(name, 'ROUND', round, 'pigs', pigs.length)
      for (const p of pigs) {
        const wheat = bot.inventory.items().find(i => i.name === 'wheat')
        if (!wheat) { log(name, 'NO_WHEAT'); break }
        try {
          await bot.equip(wheat, 'hand')
          await bot.lookAt(p.position.offset(0, 0.8, 0))
          await bot.activateEntityAt(p, p.position.offset(0, 0.8, 0))
          log(name, 'FED', p.id)
        } catch (e) { log(name, 'FED_ERR', e.message) }
        await sleep(1200)
      }
      await sleep(2000)
    }
    bot.quit('done')
  })
  bot.on('error', e => log(name, 'ERR', e.message))
  bot.on('kicked', r => log(name, 'KICK', JSON.stringify(r)))
}

start('BreederA')
start('BreederB')
setTimeout(() => process.exit(0), 45000)
