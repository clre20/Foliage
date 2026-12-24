// afk.js <port> <count> <seconds>: players that only stand still
const m = require('mineflayer'), N = +process.argv[3], T = +process.argv[4] * 1000;
for (let i = 0; i < N; i++) setTimeout(() => { const b = m.createBot({ host: '127.0.0.1', port: +process.argv[2], username: 'Afk' + (i + 1), auth: 'offline', version: '26.1', hideErrors: true, viewDistance: 6, physicsEnabled: true }); b.on('spawn', () => { b.creative && b.creative.startFlying(); }); b.on('kicked', r => console.log(i, 'kicked', JSON.stringify(r).slice(0, 200))); b.on('error', e => console.log(i, e.message)); }, i * 1500);
setTimeout(() => process.exit(), T);
