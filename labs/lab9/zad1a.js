function printAsync(s, cb) {
    const delay = Math.floor((Math.random() * 1000) + 500);
    setTimeout(function() {
        console.log(s);
        if (cb) cb();
    }, delay);
}

function task(n) {
    return new Promise((resolve) => {
        printAsync(n, function() {
            resolve(n);
        });
    });
}

function loop(m) {
    let chain = Promise.resolve();
    for (let i = 0; i < m; i++) {
        chain = chain
            .then(() => task(1))
            .then(() => task(2))
            .then(() => task(3));
    }
    return chain.then(() => console.log('done'));
}

loop(4);
