package com.github.bw397.sdk;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SdkConfigTest {

    @TempDir
    Path dir;

    private static SdkConfig.Setting known(String key) {
        return SdkConfig.KNOWN.stream().filter(s -> s.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void readsUpdatesAndPreservesLayout() throws IOException {
        Path file = dir.resolve("etc/config");
        Files.createDirectories(file.getParent());
        Files.writeString(file, """
                # my comment
                sdkman_auto_answer=false
                sdkman_curl_max_time=10
                my_custom=hello
                """);
        SdkConfig config = SdkConfig.load(file);
        assertEquals("false", config.get(known("sdkman_auto_answer")));
        assertEquals("60", config.get(known("sdkman_curl_retry_max_time"))); // default
        SdkConfig.Setting custom = config.settings().getLast();
        assertEquals("my_custom", custom.key());
        assertEquals(SdkConfig.Type.TEXT, custom.type());

        config.set(known("sdkman_auto_answer"), "true");
        config.set(known("sdkman_curl_max_time"), "30");
        config.set(known("sdkman_curl_retry"), "0");     // default, not in file -> not written
        config.set(known("sdkman_curl_continue"), "false"); // not in file -> appended
        config.save();

        assertEquals("""
                # my comment
                sdkman_auto_answer=true
                sdkman_curl_max_time=30
                my_custom=hello
                sdkman_curl_continue=false
                """, Files.readString(file));
    }

    @Test
    void infersTypes() {
        assertEquals(SdkConfig.Type.BOOLEAN, SdkConfig.infer("true"));
        assertEquals(SdkConfig.Type.INTEGER, SdkConfig.infer("42"));
        assertEquals(SdkConfig.Type.TEXT, SdkConfig.infer("abc"));
    }
}
