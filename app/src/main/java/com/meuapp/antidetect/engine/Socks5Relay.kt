package com.meuapp.antidetect.engine

import java.io.DataInputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Servidor SOCKS5 local (127.0.0.1, sem auth) que repassa para o SOCKS5
 * remoto fazendo a autenticação usuário/senha. O Gecko não sabe autenticar SOCKS5.
 */
class Socks5Relay(
    private val upHost: String,
    private val upPort: Int,
    private val user: String,
    private val pass: String
) {
    fun start(): Int {
        val s = ServerSocket(0, 64, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true, name = "socks-relay") {
            while (!s.isClosed) {
                val c = try { s.accept() } catch (_: IOException) { break }
                thread(isDaemon = true, name = "socks-conn") { handle(c) }
            }
        }
        return s.localPort
    }

    private fun readAddr(inp: DataInputStream, atyp: Int): ByteArray? = when (atyp) {
        1 -> ByteArray(4).also { inp.readFully(it) }
        4 -> ByteArray(16).also { inp.readFully(it) }
        3 -> {
            val l = inp.readUnsignedByte()
            ByteArray(1 + l).also { it[0] = l.toByte(); inp.readFully(it, 1, l) }
        }
        else -> null
    }

    private fun handle(client: Socket) {
        var up: Socket? = null
        try {
            client.tcpNoDelay = true
            val cin = DataInputStream(client.getInputStream())
            val cout = client.getOutputStream()

            // 1) saudação do Gecko (aceita sem autenticação)
            if (cin.readUnsignedByte() != 5) return
            cin.readFully(ByteArray(cin.readUnsignedByte()))
            cout.write(byteArrayOf(5, 0)); cout.flush()

            // 2) pedido de conexão
            val head = ByteArray(4); cin.readFully(head)
            val addr = readAddr(cin, head[3].toInt() and 0xFF) ?: return
            val port = ByteArray(2); cin.readFully(port)
            if (head[1].toInt() != 1) { // só CONNECT
                cout.write(byteArrayOf(5, 7, 0, 1, 0, 0, 0, 0, 0, 0)); cout.flush(); return
            }

            // 3) proxy remoto + autenticação
            val u = Socket().also { up = it }
            u.connect(InetSocketAddress(upHost, upPort), 15000)
            u.tcpNoDelay = true
            val uin = DataInputStream(u.getInputStream())
            val uout = u.getOutputStream()
            uout.write(byteArrayOf(5, 2, 0, 2)); uout.flush()
            if (uin.readUnsignedByte() != 5) return
            when (uin.readUnsignedByte()) {
                0 -> {}
                2 -> {
                    val ub = user.toByteArray()
                    val pb = pass.toByteArray()
                    val auth = ByteArray(3 + ub.size + pb.size)
                    auth[0] = 1
                    auth[1] = ub.size.toByte()
                    ub.copyInto(auth, 2)
                    auth[2 + ub.size] = pb.size.toByte()
                    pb.copyInto(auth, 3 + ub.size)
                    uout.write(auth); uout.flush()
                    uin.readUnsignedByte()
                    if (uin.readUnsignedByte() != 0) return // credenciais recusadas
                }
                else -> return
            }

            // 4) repassa o pedido e devolve a resposta
            uout.write(head + addr + port); uout.flush()
            val rh = ByteArray(4); uin.readFully(rh)
            val ra = readAddr(uin, rh[3].toInt() and 0xFF) ?: return
            val rp = ByteArray(2); uin.readFully(rp)
            cout.write(rh + ra + rp); cout.flush()
            if (rh[1].toInt() != 0) return

            // 5) túnel nos dois sentidos
            val other = up!!
            thread(isDaemon = true, name = "socks-pipe") { pipe(other, client) }
            pipe(client, other)
        } catch (_: Exception) {
        } finally {
            runCatching { client.close() }
            runCatching { up?.close() }
        }
    }

    private fun pipe(src: Socket, dst: Socket) {
        try {
            src.getInputStream().copyTo(dst.getOutputStream(), 16 * 1024)
        } catch (_: IOException) {
        } finally {
            runCatching { src.close() }
            runCatching { dst.close() }
        }
    }
}
