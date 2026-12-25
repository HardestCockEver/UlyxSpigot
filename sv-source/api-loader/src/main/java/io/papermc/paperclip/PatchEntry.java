package io.papermc.paperclip;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Map;
import paperclip.libs.io.sigpipe.jbsdiff.InvalidHeaderException;
import paperclip.libs.io.sigpipe.jbsdiff.Patch;
import paperclip.libs.org.apache.commons.compress.compressors.CompressorException;

record PatchEntry(String location, byte[] originalHash, byte[] patchHash, byte[] outputHash, String originalPath, String patchPath, String outputPath) {
    private static boolean announced = false;

    static PatchEntry[] parse(BufferedReader reader) throws IOException {
        PatchEntry[] result = new PatchEntry[8];
        int index = 0;

        String line;
        while ((line = reader.readLine()) != null) {
            PatchEntry data = parseLine(line);
            if (data != null) {
                if (index == result.length) {
                    result = Arrays.copyOf(result, index * 2);
                }

                result[index++] = data;
            }
        }

        return index != result.length ? Arrays.copyOf(result, index) : result;
    }

    private static PatchEntry parseLine(String line) {
        if (line.isBlank()) {
            return null;
        } else if (line.startsWith("#")) {
            return null;
        } else {
            String[] parts = line.split("\t");
            if (parts.length != 7) {
                throw new IllegalStateException("Invalid patch data line: " + line);
            } else {
                return new PatchEntry(parts[0], Util.fromHex(parts[1]), Util.fromHex(parts[2]), Util.fromHex(parts[3]), parts[4], parts[5], parts[6]);
            }
        }
    }

    void applyPatch(Map<String, Map<String, URL>> urls, Path originalRootDir, Path repoDir) throws IOException {
        Path inputDir = originalRootDir.resolve("META-INF").resolve(this.location);
        Path targetDir = repoDir.resolve(this.location);
        Path inputFile = inputDir.resolve(this.originalPath);
        Path outputFile = targetDir.resolve(this.outputPath);
        if (Files.exists(outputFile) && Util.isFileValid(outputFile, this.outputHash)) {
            urls.get(this.location).put(this.originalPath, outputFile.toUri().toURL());
        } else {
            if (!announced) {
                System.out.println("Applying patches");
                announced = true;
            }

            if (Files.notExists(inputFile)) {
                throw new IllegalStateException("Input file not found: " + inputFile);
            } else if (!Util.isFileValid(inputFile, this.originalHash)) {
                throw new IllegalStateException("Hash check of input file failed for " + inputFile);
            } else {
                String fullPatchPath = "/META-INF/" + Util.endingSlash(this.location) + this.patchPath;
                InputStream patchStream = PatchEntry.class.getResourceAsStream(fullPatchPath);
                if (patchStream == null) {
                    throw new IllegalStateException("Patch file not found: " + fullPatchPath);
                } else {
                    byte[] patchBytes = Util.readFully(patchStream);
                    if (!Util.isDataValid(patchBytes, this.patchHash)) {
                        throw new IllegalStateException("Hash check of patch file failed for " + fullPatchPath);
                    } else {
                        byte[] originalBytes = Util.readBytes(inputFile);

                        try {
                            if (!Files.isDirectory(outputFile.getParent())) {
                                Files.createDirectories(outputFile.getParent());
                            }

                            try (OutputStream outStream = new BufferedOutputStream(
                                    Files.newOutputStream(outputFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)
                                )) {
                                Patch.patch(originalBytes, patchBytes, outStream);
                            }
                        } catch (InvalidHeaderException | IOException | CompressorException var17) {
                            throw Util.fail("Failed to patch " + inputFile, var17);
                        }

                        if (!Util.isFileValid(outputFile, this.outputHash)) {
                            throw new IllegalStateException("Patch not applied correctly for " + this.outputPath);
                        } else {
                            urls.get(this.location).put(this.originalPath, outputFile.toUri().toURL());
                        }
                    }
                }
            }
        }
    }
}
