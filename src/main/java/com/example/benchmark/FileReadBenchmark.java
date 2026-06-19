package com.example.benchmark;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Thread)
@Warmup(iterations = 3, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@Fork(1)
public class FileReadBenchmark {

    private static final String FILE_PATH = "data/sample_10mb.txt";

    private Path filePath;

    @Setup
    public void setup() throws IOException {
        filePath = Paths.get(FILE_PATH);
        if (!Files.exists(filePath)) {
            throw new IOException(
                    "Test data file not found: " + filePath.toAbsolutePath());
        }
        long sizeBytes = Files.size(filePath);
        System.out.printf("[setup] data file: %s (%.2f MB)%n",
                filePath.toAbsolutePath(), sizeBytes / (1024.0 * 1024.0));
    }

    /**
     * Benchmark 1: Files.readAllBytes
     * Reads the entire file in one shot using {@link Files#readAllBytes(Path)}.
     * Simple but allocates a single large byte array on the heap.
     */
    @Benchmark
    public byte[] readAllBytes() throws IOException {
        return Files.readAllBytes(filePath);
    }

    /**
     * Benchmark 2: BufferedReader with char[] chunks
     * Reads through a {@link BufferedReader} draining into a char buffer.
     * Measures character-stream overhead vs raw bytes.
     */
    @Benchmark
    public long readWithBufferedReader() throws IOException {
        long charCount = 0;
        try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
            char[] buf = new char[8 * 1024]; // 8 KiB
            int read;
            while ((read = reader.read(buf)) != -1) {
                charCount += read;
            }
        }
        return charCount;
    }

    /**
     * Benchmark 3: NIO FileChannel with direct ByteBuffer
     * Uses a {@link FileChannel} with an off-heap (direct) {@link ByteBuffer}.
     * Typically the fastest path for large sequential reads on most OSes.
     */
    @Benchmark
    public long readWithFileChannel() throws IOException {
        long byteCount = 0;
        try (FileChannel channel = FileChannel.open(filePath, StandardOpenOption.READ)) {
            ByteBuffer buf = ByteBuffer.allocateDirect(8 * 1024); // 8kb
            int read;
            while ((read = channel.read(buf)) != -1) {
                byteCount += read;
                buf.clear();
            }
        }
        return byteCount;
    }

    public static void main(String[] args) throws RunnerException {
        Options opt = new OptionsBuilder()
                .include(FileReadBenchmark.class.getSimpleName())
                .build();
        new Runner(opt).run();
    }
}
