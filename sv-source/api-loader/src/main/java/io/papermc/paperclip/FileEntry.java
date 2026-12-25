package io.papermc.paperclip;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.ReadableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Map;

record FileEntry(byte[] hash, String id, String path) {
    static FileEntry[] parse(BufferedReader reader) throws IOException {
        FileEntry[] result = new FileEntry[8];
        int index = 0;

        String line;
        while ((line = reader.readLine()) != null) {
            FileEntry data = parseLine(line);
            if (index == result.length) {
                result = Arrays.copyOf(result, index * 2);
            }

            result[index++] = data;
        }

        return index != result.length ? Arrays.copyOf(result, index) : result;
    }

    private static FileEntry parseLine(String line) {
        String[] parts = line.split("\t");
        if (parts.length != 3) {
            throw new IllegalStateException("Malformed library entry: " + line);
        } else {
            return new FileEntry(Util.fromHex(parts[0]), parts[1], parts[2]);
        }
    }

    void extractFile(Map<String, URL> urls, PatchEntry[] patches, String targetName, Path originalRootDir, String baseDir, Path outputDir) throws IOException {
        for (PatchEntry patch : patches) {
            if (patch.location().equals(targetName) && patch.outputPath().equals(this.path)) {
                return;
            }
        }

        Path outputFile = outputDir.resolve(this.path);
        if (Files.exists(outputFile) && Util.isFileValid(outputFile, this.hash)) {
            urls.put(this.path, outputFile.toUri().toURL());
        } else {
            String filePath = Util.endingSlash(baseDir) + this.path;
            InputStream fileStream = FileEntry.class.getResourceAsStream(filePath);
            if (fileStream == null) {
                if (originalRootDir == null) {
                    throw new IllegalStateException(this.path + " not found in our jar, and no original jar provided");
                }

                Path originalFile = originalRootDir.resolve(filePath);
                if (Files.notExists(originalFile)) {
                    throw new IllegalStateException(this.path + " not found in our jar or in the original jar");
                }

                fileStream = Files.newInputStream(originalFile);
            }

            if (!Files.isDirectory(outputFile.getParent())) {
                Files.createDirectories(outputFile.getParent());
            }

            Files.deleteIfExists(outputFile);
            InputStream stream = fileStream;

            try (
                ReadableByteChannel inputChannel = Channels.newChannel(fileStream);
                FileChannel outputChannel = FileChannel.open(
                    outputFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING
                );
            ) {
                outputChannel.transferFrom(inputChannel, 0L, Long.MAX_VALUE);
            } catch (Throwable var20) {
                if (fileStream != null) {
                    try {
                        stream.close();
                    } catch (Throwable var15) {
                        var20.addSuppressed(var15);
                    }
                }

                throw var20;
            }

            if (fileStream != null) {
                fileStream.close();
            }

            if (!Util.isFileValid(outputFile, this.hash)) {
                throw new IllegalStateException("Hash check failed for extract filed " + outputFile);
            } else {
                urls.put(this.path, outputFile.toUri().toURL());
            }
        }
    }
}
