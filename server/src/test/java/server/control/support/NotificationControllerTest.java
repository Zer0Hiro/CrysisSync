package server.control.support;

import common.entity.resource.Resource;
import common.protocol.MessageType;
import ocsfplus.protocol.MessageEnvelope;
import org.junit.jupiter.api.Test;
import server.testutil.FakeResourceDAO;
import server.testutil.RecordingBroadcaster;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationControllerTest {

    @Test
    void broadcastResourceUpdateSendsOneResourceUpdatedPush() throws Exception {
        RecordingBroadcaster broadcaster = new RecordingBroadcaster();
        Resource item = FakeResourceDAO.withTask2Equipment().findAll().get(0);

        new NotificationController(broadcaster).broadcastResourceUpdate(item);

        assertEquals(1, broadcaster.sent.size());
        MessageEnvelope push = broadcaster.sent.get(0);
        assertTrue(push.isPush());
        assertTrue(push.isAction(MessageType.RESOURCE_UPDATED));
        assertSame(item, push.getPayload());
    }

    @Test
    void needsABroadcaster() {
        assertThrows(NullPointerException.class, () -> new NotificationController(null));
    }
}
