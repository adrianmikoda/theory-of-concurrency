const { getFiles, countLines, saveTime } = require('./common');

const dir = process.argv[2] || './pam08';
const files = getFiles(dir);

const start = performance.now();
let total = 0;

function next(i) {
    if (i === files.length) {
        const time = performance.now() - start;
        console.log('Total lines:', total);
        console.log(`Time: ${time.toFixed(2)} ms`);
        saveTime('sync', time);
        return;
    }
    countLines(files[i], function(count) {
        total += count;
        next(i + 1);
    });
}

next(0);
