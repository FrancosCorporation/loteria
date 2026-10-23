'use strict';

const { main } = require('./lib/cli');

if (require.main === module) {
  main().catch(error => {
    console.error('Falha: ' + error.message);
    process.exitCode = 1;
  });
}

module.exports = { main };
