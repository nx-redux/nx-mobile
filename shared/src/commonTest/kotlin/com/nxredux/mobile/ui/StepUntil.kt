package com.nxredux.mobile.ui

/**
 * Runs [step] until [done]. A loop that never gets there fails after [limit] steps: a plain `while` over calls that
 * never suspend would hang the suite, since runTest's timeout cannot stop it.
 */
internal inline fun stepUntil(done: () -> Boolean, limit: Int = 200, step: () -> Unit) {
    var steps = 0
    while (!done()) {
        check(steps++ < limit) { "not reached in $limit steps" }
        step()
    }
}
