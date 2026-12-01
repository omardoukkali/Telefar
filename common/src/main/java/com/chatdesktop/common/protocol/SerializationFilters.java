package com.chatdesktop.common.protocol;

import java.io.ObjectInputFilter;

public final class SerializationFilters {

    public static final ObjectInputFilter PROTOCOL = ObjectInputFilter.Config.createFilter(
            "maxdepth=20;maxarray=10000;"
                    + "com.chatdesktop.common.**;"
                    + "java.lang.*;java.util.*;java.time.*;"
                    + "!*");

    private SerializationFilters() {
    }
}