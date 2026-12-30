package net.omnessempire.skyblock.data;

import java.util.Map;

/** Expected refusal of a player action. Carries a message key and typed arguments, never text. */
public final class Reject extends RuntimeException {
    public final String key;
    public final transient Map<String, Object> args;
    public Reject(String key, Object... kv) {
        super(key, null, false, false);
        this.key = key;
        Map<String, Object> m = new java.util.HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        args = m;
    }
}
