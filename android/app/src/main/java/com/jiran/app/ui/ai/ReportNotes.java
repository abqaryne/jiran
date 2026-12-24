package com.jiran.app.ui.ai;

import com.jiran.app.data.AiReportRepository;
import com.jiran.app.domain.ai.AiFeature;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** One private file per unacknowledged write. A retry replaces only its own copy. */
final class ReportNotes {
    private final Path directory;

    ReportNotes(Path root, String account, String source) {
        String key = account.length() + ":" + account + source;
        directory = root.resolve("ai-reports").resolve(UUID.nameUUIDFromBytes(
                key.getBytes(StandardCharsets.UTF_8)).toString());
    }

    void save(String id, AiFeature feature, String note) throws IOException {
        Files.createDirectories(directory);
        Path temp = directory.resolve("saving");
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(temp))) {
            out.writeUTF(feature.stored);
            out.writeUTF(note);
        }
        Files.move(temp, directory.resolve(id), StandardCopyOption.ATOMIC_MOVE);
    }

    void restore(AiReportViewModel.Draft draft) throws IOException {
        if (!Files.exists(directory)) { return; }
        try (java.nio.file.DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
            for (Path file : files) {
                String id = file.getFileName().toString();
                if ("saving".equals(id)) { continue; }
                try (DataInputStream in = new DataInputStream(Files.newInputStream(file))) {
                    draft.feature = AiFeature.fromStored(in.readUTF());
                    draft.note = in.readUTF();
                    draft.id = id;
                    draft.problem = AiReportRepository.Problem.UNCONFIRMED;
                    return;
                }
            }
        }
    }

    void accepted(String id) {
        discard(id);
    }

    boolean discard(String id) {
        if (id == null) { return true; }
        try {
            Files.deleteIfExists(directory.resolve(id));
            return true;
        } catch (IOException ignored) {
            return false;
        }
    }
}
