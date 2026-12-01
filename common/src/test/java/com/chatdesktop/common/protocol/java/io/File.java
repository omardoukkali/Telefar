package com.chatdesktop.common.protocol;

import com.chatdesktop.common.model.Message;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SerializationFilterTest {

    private static byte[] serialize(Object o) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(o);
        }
        return bytes.toByteArray();
    }

    private static Object deserialize(byte[] data) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(data))) {
            in.setObjectInputFilter(SerializationFilters.PROTOCOL);
            return in.readObject();
        }
    }

    @Test
    void acceptsProtocolPacket() throws Exception {
        Packet packet = new Packet.SendMessageRequest(2L, "salut");
        assertEquals(packet, deserialize(serialize(packet)));
    }

    @Test
    void acceptsPacketContainingMessages() throws Exception {
        Message message = new Message(1, 1, 2, "bonjour");
        Packet packet = new Packet.HistoryResponse(new ArrayList<>(List.of(message)));
        assertInstanceOf(Packet.HistoryResponse.class, deserialize(serialize(packet)));
    }

    @Test
    void rejectsForeignClasses() throws Exception {
        byte[] data = serialize(new File("x"));
        assertThrows(InvalidClassException.class, () -> deserialize(data));
    }
}