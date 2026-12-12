package cn.ghostkokoro.viafix;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.SessionKeys26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.KeyExchangeProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Session;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public final class ViaKeyExchangeProvider implements KeyExchangeProvider {

    private static final Map<UserConnection, SessionKeys26_4> SESSION_KEYS =
            Collections.synchronizedMap(new WeakHashMap<UserConnection, SessionKeys26_4>());

    public static SessionKeys26_4 sessionKeys(UserConnection connection) {
        return SESSION_KEYS.get(connection);
    }

    @Override
    public void handleKeyExchange(UserConnection connection, KeyExchange exchange) {
        SessionKeys26_4 keys = exchange.sessionKeys();
        SESSION_KEYS.put(connection, keys);

        if (exchange.shouldAuthenticate()) {
            try {
                Minecraft mc = Minecraft.getMinecraft();
                Session session = mc.getSession();
                mc.getSessionService().joinServer(session.getProfile(), session.getToken(),
                        keys.authenticationDigest());
            } catch (Exception e) {
                throw new RuntimeException("Failed to join session server", e);
            }
        }

        exchange.sendResponse();
    }
}
