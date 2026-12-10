package com.github.bw397.sdk;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SdkOutputParserTest {

    private static String fixture(String name) throws IOException {
        try (InputStream in = SdkOutputParserTest.class.getResourceAsStream(name)) {
            assertNotNull(in, name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void parsesCandidateList() throws IOException {
        List<Candidate> list = SdkOutputParser.parseCandidates(fixture("list.txt"));
        assertTrue(list.size() >= 3);
        Candidate activemq = list.get(0);
        assertEquals("activemq", activemq.id());
        assertEquals("Apache ActiveMQ Classic", activemq.name());
        assertEquals("5.17.1", activemq.latest());
        assertEquals("https://activemq.apache.org/", activemq.homepage());
        assertEquals("Apache ActiveMQ is a popular open source, multi-protocol, Java-based message "
                + "broker. It supports AMQP, STOMP, MQTT and JMS, so clients written in a broad "
                + "range of languages and platforms can exchange messages over common "
                + "infrastructure.", activemq.description());
        assertEquals("ant", list.get(1).id());
        assertEquals("Ant", list.get(1).name());
        assertEquals("https://ant.apache.org/", list.get(1).homepage());
        assertTrue(list.get(1).description().startsWith("Apache Ant is a Java library"));
        assertEquals(80, list.size());
        assertTrue(list.stream().allMatch(c -> !c.description().isEmpty() && c.homepage().startsWith("http")));
        Candidate jmc = list.stream().filter(c -> c.id().equals("jmc")).findFirst().orElseThrow();
        assertEquals("JDK Mission Control", jmc.name()); // URL directly after the version
        Candidate gcn = list.stream().filter(c -> c.id().equals("gcn")).findFirst().orElseThrow();
        assertTrue(gcn.description().startsWith("Graal Cloud Native (GCN) is")); // parentheses in text
    }

    @Test
    void parsesCurrent() throws IOException {
        Map<String, String> current = SdkOutputParser.parseCurrent(fixture("current.txt"));
        assertEquals("9.9.3", current.get("gradle"));
        assertEquals("3.10.1", current.get("scala"));
        assertEquals("21.0.13.1.2-amzn", current.get("java"));
        assertEquals(4, current.size());
    }

    @Test
    void parsesLegacyCurrent() throws IOException {
        Map<String, String> current = SdkOutputParser.parseCurrent(fixture("current-legacy.txt"));
        assertEquals(Map.of("gradle", "9.9.3", "jbang", "0.143.0", "scala", "3.10.1"), current);
    }

    @Test
    void parsesGridVersions() throws IOException {
        List<CandidateVersion> versions = SdkOutputParser.parseVersions(fixture("list-scala.txt"));
        assertTrue(versions.size() > 50);
        CandidateVersion first = versions.getFirst();
        assertEquals("3.10.1", first.identifier());
        assertTrue(first.installed());
        assertTrue(first.current());
        CandidateVersion other = versions.stream().filter(v -> v.identifier().equals("3.3.9")).findFirst().orElseThrow();
        assertFalse(other.installed());
        assertTrue(versions.stream().filter(v -> v.identifier().equals("3.10.0")).findFirst().orElseThrow().installed());
        assertEquals(2, versions.stream().filter(CandidateVersion::installed).count());
        // column-major order: newest to oldest
        assertEquals(List.of("3.10.1", "3.10.0", "3.9.0", "3.8.4"),
                versions.subList(0, 4).stream().map(CandidateVersion::identifier).toList());
        assertEquals("2.10.1", versions.getLast().identifier());
    }

    @Test
    void parsesJavaTable() throws IOException {
        List<CandidateVersion> versions = SdkOutputParser.parseVersions(fixture("list-java.txt"));
        assertEquals(new CandidateVersion("Corretto", "27.0.1.1.4", "27.0.1.1.4-amzn", false, false, false),
                versions.getFirst());
        // vendor carries over to following rows
        assertEquals("Corretto", versions.get(1).vendor());
        assertTrue(versions.stream().anyMatch(v -> v.identifier().equals("6.0.119.0-zulu")));
        assertTrue(versions.stream().noneMatch(v -> v.identifier().equalsIgnoreCase("Identifier")));
    }

    @Test
    void parsesJavaTableMarkers() {
        String out = """
                ================================================================================
                Available Java Versions for Linux 64bit
                ================================================================================
                 Vendor        | Use | Version      | Dist    | Status     | Identifier
                --------------------------------------------------------------------------------
                 Temurin       | >>> | 21.0.5       | tem     | installed  | 21.0.5-tem
                               |     | 17.0.13      | tem     | installed  | 17.0.13-tem
                               |     | 11.0.25      | tem     |            | 11.0.25-tem
                 Zulu          | > * | 21.0.5       | zulu    |            | 21.0.5-zulu
                               | +   | 8.0.1        | zulu    |            | 8.0.1-zulu
                ================================================================================
                """;
        List<CandidateVersion> v = SdkOutputParser.parseVersions(out);
        assertEquals(5, v.size());
        assertTrue(v.get(0).current() && v.get(0).installed());
        assertTrue(v.get(1).installed() && !v.get(1).current());
        assertFalse(v.get(2).installed());
        assertEquals("Zulu", v.get(3).vendor());
        assertTrue(v.get(3).current() && v.get(3).installed());
        assertTrue(v.get(4).localOnly());
    }
}
