package blbl.cat3399.feature.live

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.DeflaterOutputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveMessageClientTest {
    @Test
    fun decodesAuthAndMultipleMessagesInOneZlibPacket() {
        val auth = packet(1, "{\"code\":0}".toByteArray(), op = 8)
        val messages = packet(0, "弹幕".toByteArray()) + packet(1, "醒目留言".toByteArray())
        val received = mutableListOf<Pair<Int, String>>()
        decodeLivePackets(auth + packet(2, compress(messages))) { op, body ->
            received.add(op to body.toString(Charsets.UTF_8))
        }
        assertEquals(listOf(8 to "{\"code\":0}", 5 to "弹幕", 5 to "醒目留言"), received)
    }

    @Test
    fun skipsCorruptAndTruncatedZlibWithoutDeliveringPartialMessages() {
        val compressed = compress(packet(0, "不完整".toByteArray()))
        val truncated = compressed.copyOf(compressed.size - 2)
        val bytes = packet(2, byteArrayOf(1, 2, 3)) + packet(2, truncated) + packet(0, "正常".toByteArray())
        val received = mutableListOf<String>()
        decodeLivePackets(bytes) { _, body -> received.add(body.toString(Charsets.UTF_8)) }
        assertEquals(listOf("正常"), received)
    }

    @Test
    fun rejectsInvalidLengthsAndUnknownMessageVersions() {
        val invalid = packet(0, byteArrayOf(1))
        val cases = listOf(
            invalid.copyOf(16),
            ByteBuffer.wrap(invalid.copyOf()).putInt(0, Int.MAX_VALUE).array(),
            ByteBuffer.wrap(invalid.copyOf()).putShort(4, 8).array(),
            packet(99, byteArrayOf(1)),
        )
        for (bytes in cases) {
            decodeLivePackets(bytes) { _, _ -> error("无效数据包被当作消息处理") }
        }
    }

    private fun packet(version: Int, body: ByteArray, op: Int = 5): ByteArray =
        ByteBuffer.allocate(16 + body.size)
            .putInt(16 + body.size)
            .putShort(16)
            .putShort(version.toShort())
            .putInt(op)
            .putInt(1)
            .put(body)
            .array()

    private fun compress(bytes: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        DeflaterOutputStream(output).use { it.write(bytes) }
        return output.toByteArray()
    }
}
