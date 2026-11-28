package com.nxredux.mobile.nexlocal

/** `<address the players reach this machine at>`: Mario Kart 8's server and the NAT check server, until Ctrl-C. */
fun main(args: Array<String>) {
    val host = args.firstOrNull() ?: run { System.err.println("usage: nexlocal <this machine's LAN address>"); return }
    val log = Log(verbose = "-q" !in args)
    GameServer(GameServerConfig.marioKart8(host), log).start()
    NatCheck(host, log).start()
    FriendsServer(host, log).start()
    log.i("main", "Mario Kart 8 local server on $host; Cemu's nx_local_online.txt: host=$host port=60000 pid=<unique per device>")
    Thread.currentThread().join()
}
