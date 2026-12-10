package com.github.bw397.sdk;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ProjectEnvTest {

    @TempDir
    Path dir;

    @Test
    void createsFileWithHeader() throws IOException {
        ProjectEnv env = ProjectEnv.load(dir);
        assertFalse(env.exists());
        env.set("java", "21.0.5-tem");
        env.save();
        assertEquals("""
                # Enable auto-env through the sdkman_auto_env config
                # Add key=value pairs of SDKs to use below
                java=21.0.5-tem
                """, Files.readString(dir.resolve(".sdkmanrc")));
    }

    @Test
    void updatesAndRemovesEntries() throws IOException {
        Files.writeString(dir.resolve(".sdkmanrc"), """
                # comment
                java=17.0.1-tem
                gradle=8.5
                #maven=3.9.0
                """);
        ProjectEnv env = ProjectEnv.load(dir);
        assertEquals("17.0.1-tem", env.get("java"));
        assertNull(env.get("maven"));
        env.set("java", "21.0.5-tem");
        env.set("gradle", null);
        env.set("scala", "3.10.1");
        env.save();
        assertEquals("""
                # comment
                java=21.0.5-tem
                #maven=3.9.0
                scala=3.10.1
                """, Files.readString(dir.resolve(".sdkmanrc")));
    }
}
