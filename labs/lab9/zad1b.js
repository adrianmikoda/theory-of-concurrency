const async = require('async');

function printAsync(s, cb) {
    const delay = Math.floor((Math.random() * 1000) + 500);
    setTimeout(function() {
        console.log(s);
        if (cb) cb();
    }, delay);
}

function task(n) {
    return function(cb) {
        printAsync(n, cb);
    };
}

function loop(m) {
    const tasks = [];
    for (let i = 0; i < m; i++) {
        tasks.push(task(1), task(2), task(3));
    }
    async.waterfall(tasks, function() {
        console.log('done');
    });
}

loop(4);
