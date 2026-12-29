package dev.universaladmin.minimotd;

import com.google.gson.JsonParseException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Asks a server for its entry in the server list the way a player's game
 * does. Only this shows what players really see: any other plugin may change
 * the answer after this extension.
 */
final class ServerListPing {

    private static final int TIMEOUT_MILLIS = 3_000;
    private static final int LARGEST_ANSWER = 4 * 1024 * 1024;
    private static final int NEXT_IS_STATUS = 1;

    private ServerListPing() {
    }

    /**
     * Blocks until the answer is there.
     *
     * @throws IOException if there is none within a few seconds, or it is not one of a Minecraft server
     */
    static ListEntry ask(InetSocketAddress address, int protocol) throws IOException {
        try (Socket socket = new Socket()) {
            socket.setSoTimeout(TIMEOUT_MILLIS);
            socket.connect(address, TIMEOUT_MILLIS);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            out.write(packet(handshake(address, protocol)));
            out.write(packet(new byte[] {0}));
            out.flush();
            return ListEntry.of(answer(new DataInputStream(socket.getInputStream())));
        } catch (JsonParseException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    private static byte[] handshake(InetSocketAddress address, int protocol) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream packet = new DataOutputStream(bytes);
        packet.write(0);
        writeNumber(packet, protocol);
        byte[] host = address.getHostString().getBytes(StandardCharsets.UTF_8);
        writeNumber(packet, host.length);
        packet.write(host);
        packet.writeShort(address.getPort());
        writeNumber(packet, NEXT_IS_STATUS);
        return bytes.toByteArray();
    }

    private static String answer(DataInputStream in) throws IOException {
        byte[] bytes = new byte[length(in)];
        in.readFully(bytes);
        DataInputStream packet = new DataInputStream(new ByteArrayInputStream(bytes));
        int id = readNumber(packet);
        if (id != 0) {
            throw new IOException("Unexpected packet " + id);
        }
        byte[] text = new byte[length(packet)];
        packet.readFully(text);
        return new String(text, StandardCharsets.UTF_8);
    }

    private static int length(DataInputStream in) throws IOException {
        int length = readNumber(in);
        if (length < 0 || length > LARGEST_ANSWER) {
            throw new IOException("Unexpected length " + length);
        }
        return length;
    }

    private static byte[] packet(byte[] content) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        writeNumber(new DataOutputStream(bytes), content.length);
        bytes.write(content);
        return bytes.toByteArray();
    }

    /** The protocol's numbers: seven bits a byte, the lowest first, the eighth says that more follow. */
    private static void writeNumber(DataOutputStream out, int number) throws IOException {
        int left = number;
        while ((left & ~0x7F) != 0) {
            out.writeByte(left & 0x7F | 0x80);
            left >>>= 7;
        }
        out.writeByte(left);
    }

    private static int readNumber(DataInputStream in) throws IOException {
        int number = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int next = in.read();
            if (next < 0) {
                throw new EOFException("The server has closed the connection");
            }
            number |= (next & 0x7F) << shift;
            if ((next & 0x80) == 0) {
                return number;
            }
        }
        throw new IOException("Unexpected number");
    }
}
