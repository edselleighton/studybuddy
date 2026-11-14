package com.studyapp.security;

import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Stores values in the per-user Java Preferences node {@code com/studyapp}
 * (on Windows: {@code HKCU\Software\JavaSoft\Prefs\com\studyapp}).
 *
 * <p>The node is looked up on every call, because a node object cannot be
 * used again after {@link Preferences#removeNode()}.
 */
public final class PreferencesKeyValueStore implements KeyValueStore {

    /** Must never change: version 1 and every version 2 release use this node. */
    static final String NODE_PATH = "com/studyapp";

    private static final Logger LOG = Logger.getLogger(PreferencesKeyValueStore.class.getName());

    private static Preferences node() {
        return Preferences.userRoot().node(NODE_PATH);
    }

    @Override
    public String get(String key) {
        // Reading must not create the node, so that nothing is left behind after sign-out.
        try {
            if (!Preferences.userRoot().nodeExists(NODE_PATH)) {
                return null;
            }
        } catch (BackingStoreException e) {
            LOG.log(Level.WARNING, "Preferences could not be checked: " + e.getClass().getName());
        }
        return node().get(key, null);
    }

    @Override
    public void put(String key, String value) {
        Preferences node = node();
        node.put(key, value);
        flush(node);
    }

    @Override
    public void remove(String key) {
        try {
            if (!Preferences.userRoot().nodeExists(NODE_PATH)) {
                return;
            }
        } catch (BackingStoreException e) {
            LOG.log(Level.WARNING, "Preferences could not be checked: " + e.getClass().getName());
        }
        Preferences node = node();
        node.remove(key);
        flush(node);
    }

    @Override
    public void removeAll() {
        try {
            Preferences root = Preferences.userRoot();
            if (root.nodeExists(NODE_PATH)) {
                root.node(NODE_PATH).removeNode();
                root.flush();
            }
        } catch (BackingStoreException e) {
            throw new IllegalStateException("The saved preferences could not be removed", e);
        }
    }

    private static void flush(Preferences node) {
        try {
            node.flush();
        } catch (BackingStoreException e) {
            LOG.log(Level.WARNING, "Preferences could not be flushed", e);
        }
    }
}
