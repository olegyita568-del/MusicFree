package com.musicfree.alice

import java.io.*
import java.net.*

class Adb {
    private var s: Socket? = null
    private var i: DataInputStream? = null
    private var o: DataOutputStream? = null
    private var id = 1

    fun connect(host: String, port: Int) {
        close()
        val sock = Socket()
        sock.connect(InetSocketAddress(host, port), 5000)
        sock.soTimeout = 15000
        s = sock; i = DataInputStream(sock.getInputStream()); o = DataOutputStream(sock.getOutputStream())
        send(0x4e584e43, 0x01000001, 4096, "host::\u0000".toByteArray())
        val p = read()
        if (p.cmd == 0x48545541) throw IOException("Нужна ADB-авторизация. Сделай adb tcpip 5555 по USB.")
        if (p.cmd != 0x4e584e43) throw IOException("Не ADB?")
    }

    fun shell(cmd: String): String {
        send(0x4e45504f, id++, 0, "shell:$cmd\u0000".toByteArray())
        val sb = StringBuilder()
        while (true) {
            val p = try { read() } catch (_: Exception) { break }
            when (p.cmd) {
                0x45545257 -> { sb.append(String(p.data)); send(0x59414b4f, p.a1, p.a0, ByteArray(0)) }
                0x45534c43 -> { try { send(0x45534c43, p.a1, p.a0, ByteArray(0)) } catch (_: Exception) {}; break }
                0x59414b4f -> {}
                else -> break
            }
        }
        return sb.toString()
    }

    fun close() { try { s?.close() } catch (_: Exception) {}; s = null }

    private data class P(val cmd: Int, val a0: Int, val a1: Int, val data: ByteArray)

    private fun send(cmd: Int, a0: Int, a1: Int, data: ByteArray) {
        val b = ByteArrayOutputStream(24 + data.size)
        val d = DataOutputStream(b)
        d.i(cmd); d.i(a0); d.i(a1); d.i(data.size)
        d.i(data.sumOf { it.toInt() and 0xFF }); d.i(cmd.inv()); d.write(data)
        o!!.write(b.toByteArray()); o!!.flush()
    }

    private fun read(): P {
        val cmd = i!!.r(); val a0 = i!!.r(); val a1 = i!!.r()
        val len = i!!.r(); i!!.r()
        if (i!!.r() != cmd.inv()) throw IOException("bad magic")
        val data = ByteArray(len); if (len > 0) i!!.readFully(data)
        return P(cmd, a0, a1, data)
    }

    private fun DataOutputStream.i(v: Int) {
        write(v and 0xFF); write((v ushr 8) and 0xFF)
        write((v ushr 16) and 0xFF); write((v ushr 24) and 0xFF)
    }
    private fun DataInputStream.r(): Int {
        val a = read(); val b = read(); val c = read(); val d = read()
        if (a == -1) throw EOFException()
        return a or (b shl 8) or (c shl 16) or (d shl 24)
    }
}
