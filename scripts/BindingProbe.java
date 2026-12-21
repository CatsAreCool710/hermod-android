// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

import dalvik.system.DexClassLoader;
import java.lang.reflect.Method;

/** Load only the shrunk binding classes. No application, account, microphone or network. */
public final class BindingProbe {
    public static void main(String[] args) throws Exception {
        String dir = args[0];
        System.setProperty("jna.library.path", dir);
        ClassLoader loader = new DexClassLoader(dir + "/release.apk", null, dir,
                BindingProbe.class.getClassLoader());
        Class<?> type = loader.loadClass("uniffi.hermod_mobile.TalkKey");
        Method down = type.getMethod("down", boolean.class, boolean.class);
        try (AutoCloseable key = (AutoCloseable) type.getConstructor().newInstance()) {
            Object start = down.invoke(key, true, false);
            Object stop = down.invoke(key, true, true);
            if (!"START".equals(((Enum<?>) start).name()) || !"STOP".equals(((Enum<?>) stop).name())) {
                throw new AssertionError("TalkKey returned unexpected actions");
            }
        }
        System.out.println("Release binding round trip passed");
    }
}
