// From AgoraIO/Tools (DynamicKey/AgoraDynamicKey/java), MIT License, Copyright (c) 2023 Agora Community.
package com.biblewordings.app.call.token;

public interface PackableEx extends Packable {
    void unmarshal(ByteBuf in);
}
