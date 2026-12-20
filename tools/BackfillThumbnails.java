import com.tduck.cloud.storage.util.ImageThumbnail;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.stream.Stream;

/** Run against a local upload directory, without following symbolic links or replacing existing files. */
public final class BackfillThumbnails {
    public static void main(String[] args) throws IOException {
        if (args.length != 1 || !Files.isDirectory(Paths.get(args[0]))) {
            throw new IllegalArgumentException("Usage: BackfillThumbnails <upload-directory>");
        }
        try (Stream<Path> files = Files.walk(Paths.get(args[0]))) {
            files.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .filter(path -> ImageThumbnail.supports(path.toString()))
                    .forEach(BackfillThumbnails::generate);
        }
    }

    private static void generate(Path path) {
        Path target = path.resolveSibling(path.getFileName() + ImageThumbnail.SUFFIX);
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        try (InputStream input = Files.newInputStream(path)) {
            if (Files.size(path) > 32L * 1024 * 1024) {
                System.err.println("Skipped large file: " + path);
                return;
            }
            Files.write(target, ImageThumbnail.create(input), StandardOpenOption.CREATE_NEW);
            System.out.println(target);
        } catch (IOException | RuntimeException e) {
            System.err.println("Skipped " + path + ": " + e.getMessage());
        }
    }
}
