// From AgoraIO/Tools (DynamicKey/AgoraDynamicKey/java), MIT License, Copyright (c) 2023 Agora Community.
package com.biblewordings.app.call.token;

/**
 * Created by Li on 10/1/2016.
 */
public interface Packable {
    ByteBuf marshal(ByteBuf out);
}
