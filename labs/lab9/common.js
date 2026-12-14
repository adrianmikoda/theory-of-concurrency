const fs = require('fs');
const walkdir = require('walkdir');

function getFiles(dir) {
    return walkdir.sync(dir).filter(file => fs.statSync(file).isFile());
}

function countLines(file, cb) {
    let count = 0;
    fs.createReadStream(file).on('data', function(chunk) {
        count += chunk.toString('utf8')
            .split(/\r\n|[\n\r\u0085\u2028\u2029]/g)
            .length - 1;
    }).on('end', function() {
        console.log(file, count);
        cb(count);
    }).on('error', function(err) {
        console.error(err);
        cb(0);
    });
}

function saveTime(name, time) {
    fs.appendFileSync('results.txt', `${name},${time.toFixed(2)}\n`);
}

module.exports = { getFiles, countLines, saveTime };
