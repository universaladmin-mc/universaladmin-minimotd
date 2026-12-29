package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class ServerListPingTest {

    private static final String ANSWER = """
            {"description":{"text":"One","color":"red","extra":["\\nTwo"]},
             "players":{"max":20,"online":2,"sample":[{"id":"00000000-0000-0000-0000-000000000000","name":"Alex"}]},
             "version":{"name":"Paper 1.21.11","protocol":774},"favicon":"data:image/png;base64,"}""";

    @Test
    void asksAsTheGameDoesAndReadsTheAnswer() throws Exception {
        CompletableFuture<byte[]> asked = new CompletableFuture<>();
        try (ServerSocket server = server(ANSWER, asked)) {
            ListEntry entry = ServerListPing.ask(new InetSocketAddress(server.getInetAddress(), server.getLocalPort()), 774);

            assertEquals("One\nTwo", PlainTextComponentSerializer.plainText().serialize(entry.text()));
            assertEquals(2, entry.online());
            assertEquals(20, entry.max());
            assertEquals(List.of("Alex"), entry.names());
            assertEquals(774, entry.protocol());
            assertTrue(entry.icon());
            byte[] question = asked.get();
            // Length, handshake, 774 in seven bits a byte.
            assertArrayEquals(new byte[] {0, (byte) 0x86, 6}, java.util.Arrays.copyOfRange(question, 1, 4));
            // Status, then the empty request.
            assertArrayEquals(new byte[] {1, 1, 0}, java.util.Arrays.copyOfRange(question, question.length - 3, question.length));
        }
    }

    @Test
    void aHiddenCountAndNoTextAreFine() {
        ListEntry entry = ListEntry.of("{\"version\":{\"name\":\"\u00a7cMaintenance\",\"protocol\":1}}");

        assertEquals(ListEntry.HIDDEN, entry.online());
        assertEquals(List.of(), entry.names());
        assertEquals("\u00a7cMaintenance", entry.version());
    }

    @Test
    void anythingElseIsAnError() throws Exception {
        try (ServerSocket server = server("[1, 2]", new CompletableFuture<>())) {
            InetSocketAddress address = new InetSocketAddress(server.getInetAddress(), server.getLocalPort());
            assertThrows(IOException.class, () -> ServerListPing.ask(address, 774));
        }
        try (ServerSocket server = server(null, new CompletableFuture<>())) {
            InetSocketAddress address = new InetSocketAddress(server.getInetAddress(), server.getLocalPort());
            assertThrows(IOException.class, () -> ServerListPing.ask(address, 774));
        }
    }

    /** Answers one question; closes the connection without a word if {@code answer} is null. */
    private static ServerSocket server(String answer, CompletableFuture<byte[]> asked) throws IOException {
        ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().start(() -> {
            try (Socket socket = server.accept()) {
                InputStream in = socket.getInputStream();
                ByteArrayOutputStream question = new ByteArrayOutputStream();
                for (int packet = 0; packet < 2; packet++) {
                    int length = in.read();
                    question.write(length);
                    question.write(in.readNBytes(length));
                }
                asked.complete(question.toByteArray());
                if (answer != null) {
                    byte[] text = answer.getBytes(StandardCharsets.UTF_8);
                    ByteArrayOutputStream content = new ByteArrayOutputStream();
                    content.write(0);
                    number(content, text.length);
                    content.write(text);
                    ByteArrayOutputStream packet = new ByteArrayOutputStream();
                    number(packet, content.size());
                    packet.write(content.toByteArray());
                    socket.getOutputStream().write(packet.toByteArray());
                }
            } catch (IOException e) {
                asked.completeExceptionally(e);
            }
        });
        return server;
    }

    private static void number(ByteArrayOutputStream out, int number) {
        int left = number;
        while (left > 0x7F) {
            out.write(left & 0x7F | 0x80);
            left >>>= 7;
        }
        out.write(left);
    }
}
