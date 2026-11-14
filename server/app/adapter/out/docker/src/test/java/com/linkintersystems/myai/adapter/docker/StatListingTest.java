package com.linkintersystems.myai.adapter.docker;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.containerfile.ContainerFileEntry;
import com.linkintersystems.myai.domain.containerfile.ContainerFileKind;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StatListingTest {

    private static final Instant MODIFIED = Instant.ofEpochSecond(1794668502);

    @Test
    void parsesGnuOutputWithQuotedNamesAndEmptyFiles() {
        String output = """
                symbolic link\t7\t1794668502\t/d/lnk\t'/d/lnk' -> 'x y.log'
                regular file\t3\t1794668502\t/d/x y.log\t'/d/x y.log'
                regular empty file\t0\t1794668502\t/d/empty\t/d/empty
                directory\t4096\t1794668502\t/d/a b\t'/d/a b'
                fifo\t0\t1794668502\t/d/p\t/d/p
                """;

        assertThat(new StatListing().entries(bytes(output))).containsExactly(
                new ContainerFileEntry("lnk", ContainerFileKind.SYMLINK, 0, MODIFIED, Optional.of("x y.log")),
                new ContainerFileEntry("x y.log", ContainerFileKind.FILE, 3, MODIFIED, Optional.empty()),
                new ContainerFileEntry("empty", ContainerFileKind.FILE, 0, MODIFIED, Optional.empty()),
                new ContainerFileEntry("a b", ContainerFileKind.DIRECTORY, 0, MODIFIED, Optional.empty()),
                new ContainerFileEntry("p", ContainerFileKind.OTHER, 0, MODIFIED, Optional.empty()));
    }

    @Test
    void parsesBusyboxOutputAndRootEntriesAndUnquotesTargets() {
        String output = """
                directory\t4096\t1794668502\t/bin\t/bin
                symbolic link\t7\t1794668502\t/it's\t"/it's" -> 'it'\\''s target'
                """;

        assertThat(new StatListing().entries(bytes(output))).containsExactly(
                new ContainerFileEntry("bin", ContainerFileKind.DIRECTORY, 0, MODIFIED, Optional.empty()),
                new ContainerFileEntry("it's", ContainerFileKind.SYMLINK, 0, MODIFIED, Optional.of("it's target")));
    }

    @Test
    void skipsLinesItCannotRead() {
        assertThat(new StatListing().entries(bytes("garbage\nregular file\tx\t1\t/a\t/a\n"))).isEmpty();
    }

    private byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
