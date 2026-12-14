const { getFiles, countLines, saveTime } = require('./common');

const dir = process.argv[2] || './pam08';
const files = getFiles(dir);

function fork(calls, sharedCallback) {
    let counter = calls.length;
    const results = [];
    calls.forEach((call, i) => {
        call(function(result) {
            results[i] = result;
            counter--;
            if (counter === 0) sharedCallback(results);
        });
    });
}

const start = performance.now();

fork(files.map(file => cb => countLines(file, cb)), function(counts) {
    const total = counts.reduce((a, b) => a + b, 0);
    const time = performance.now() - start;
    console.log('Total lines:', total);
    console.log(`Time: ${time.toFixed(2)} ms`);
    saveTime('async', time);
});
