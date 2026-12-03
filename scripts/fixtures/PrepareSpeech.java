import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * Turns a recording (WAV, any rate, mono or stereo) into a speech fixture: 16 kHz, mono, 16 bit PCM, in a plain
 * 44 byte header, so that no tag of the recorder (title, software, place) stays in the file.
 *
 * Run from the repository root:
 *   java scripts/fixtures/PrepareSpeech.java &lt;input.wav&gt; &lt;output.wav&gt; [--then &lt;second.wav&gt; --gap &lt;seconds&gt;] [--noise-db &lt;snr&gt;] [--pad &lt;seconds&gt;]
 *   java scripts/fixtures/PrepareSpeech.java --silence &lt;seconds&gt; &lt;output.wav&gt;
 *   java scripts/fixtures/PrepareSpeech.java --join &lt;seconds&gt; &lt;output.wav&gt; &lt;input.wav&gt;...
 *
 * --join: a long file for testing: the inputs in the order given, again and again with a short pause between, until the
 *   file is at least this long. The texts beside the inputs (`.txt`) are joined into the one beside the output. The
 *   result is made when needed and never committed.
 * --then, --gap: the second recording follows the first after a pause (the clip with a pause, made of a synthetic voice).
 * --pad: a fade of a few milliseconds at the edges of each recording and this many seconds of room noise before and after the
 *   clip (a synthetic voice may start or end abruptly, with a click).
 * --noise-db: mixes in generated, low-pitched noise (a fan, a street) at this signal-to-noise ratio, the same every run.
 * --silence: a clip of room noise at a very low level and no speech.
 */
public class PrepareSpeech {
    private static final int RATE = 16_000;
    private static final int BITS = 16;
    private static final int HEADER_BYTES = 44;
    private static final int KERNEL_CROSSINGS = 8;
    private static final double CUTOFF_MARGIN = 0.95;
    private static final double ROOM_NOISE_DB = -60.0;
    private static final double NOISE_LOW_PASS = 0.97;
    private static final long NOISE_SEED = 42L;
    private static final double PEAK_LIMIT = 0.98;
    private static final double FADE_IN_SECONDS = 0.01;
    private static final double FADE_OUT_SECONDS = 0.02;
    /** Shorter than the pause that starts a paragraph (SpeechSegmenter), as between two sentences. */
    private static final double JOIN_GAP_SECONDS = 1.0;

    public static void main(String[] args) throws Exception {
        try {
            run(args);
        } catch (Problem problem) {
            System.err.println(problem.getMessage());
            System.exit(1);
        } catch (IOException e) {
            System.err.println("Cannot read or write a file: " + e);
            System.exit(1);
        }
    }

    private static void run(String[] args) throws Exception {
        if (args.length >= 3 && args[0].equals("--silence")) {
            double seconds = parseNumber(args[1], "--silence");
            writeWav(roomNoise((int) Math.round(seconds * RATE)), Path.of(args[2]));
            return;
        }

        if (args.length >= 4 && args[0].equals("--join")) {
            List<Path> inputs = Arrays.stream(args, 3, args.length).map(Path::of).toList();
            join(inputs, parseNumber(args[1], "--join"), Path.of(args[2]));
            return;
        }

        if (args.length < 2) {
            throw new Problem("usage: PrepareSpeech <input.wav> <output.wav> [--then <second.wav> --gap <seconds>] [--noise-db <snr>]");
        }

        Path input = Path.of(args[0]);
        Path output = Path.of(args[1]);
        String pad = option(args, "--pad");
        boolean soft = pad != null;
        double[] samples = soft ? softEdges(readMono16k(input)) : readMono16k(input);

        String second = option(args, "--then");
        if (second != null) {
            double gap = parseNumber(option(args, "--gap"), "--gap");
            double[] next = soft ? softEdges(readMono16k(Path.of(second))) : readMono16k(Path.of(second));
            samples = concat(samples, roomNoise((int) Math.round(gap * RATE)), next);
        }

        if (soft) {
            int padSamples = (int) Math.round(parseNumber(pad, "--pad") * RATE);
            samples = concat(roomNoise(padSamples), samples, roomNoise(padSamples));
        }

        String noise = option(args, "--noise-db");
        if (noise != null) {
            samples = withNoise(samples, parseNumber(noise, "--noise-db"));
        }

        writeWav(samples, output);
    }

    private static void join(List<Path> inputs, double minimumSeconds, Path output) throws IOException {
        List<double[]> clips = new ArrayList<>();
        for (Path input : inputs) {
            clips.add(readMono16k(input));
        }

        double[] gap = roomNoise((int) Math.round(JOIN_GAP_SECONDS * RATE));
        long minimum = Math.round(minimumSeconds * RATE);
        List<double[]> parts = new ArrayList<>();
        List<Path> used = new ArrayList<>();
        long length = 0;
        while (length < minimum) {
            int next = used.size() % inputs.size();
            parts.add(clips.get(next));
            parts.add(gap);
            used.add(inputs.get(next));
            length += clips.get(next).length + gap.length;
        }

        writeWav(concat(parts.toArray(double[][]::new)), output);
        joinTexts(used, output);
    }

    private static void joinTexts(List<Path> inputs, Path output) throws IOException {
        List<String> texts = new ArrayList<>();
        for (Path input : inputs) {
            Path text = textBeside(input);
            if (!Files.isRegularFile(text)) {
                System.out.println("No text beside " + input + ": no text is written.");
                return;
            }

            texts.add(Files.readString(text).strip());
        }

        Files.writeString(textBeside(output), String.join("\n", texts) + "\n");
    }

    private static Path textBeside(Path audio) {
        String name = audio.getFileName().toString();
        int dot = name.lastIndexOf('.');

        return audio.resolveSibling((dot < 0 ? name : name.substring(0, dot)) + ".txt");
    }

    private static String option(String[] args, String name) {
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equals(name)) {
                return args[i + 1];
            }
        }

        return null;
    }

    private static double parseNumber(String text, String name) {
        if (text == null) {
            throw new Problem(name + " needs a number");
        }

        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new Problem(name + " needs a number, got " + text);
        }
    }

    private static double[] readMono16k(Path file) throws IOException {
        try (AudioInputStream source = AudioSystem.getAudioInputStream(file.toFile())) {
            AudioFormat in = source.getFormat();
            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, in.getSampleRate(), BITS, in.getChannels(), in.getChannels() * 2, in.getSampleRate(), false);
            try (AudioInputStream converted = AudioSystem.getAudioInputStream(pcm, source)) {
                double[] mono = toMono(converted.readAllBytes(), in.getChannels());
                return resample(mono, in.getSampleRate());
            }
        } catch (UnsupportedAudioFileException | IllegalArgumentException e) {
            throw new Problem(file + " is not a WAV file this script reads (PCM, 8 to 32 bit): " + e.getMessage());
        }
    }

    private static double[] toMono(byte[] bytes, int channels) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int frames = bytes.length / 2 / channels;
        double[] mono = new double[frames];
        for (int frame = 0; frame < frames; frame++) {
            double sum = 0.0;
            for (int channel = 0; channel < channels; channel++) {
                sum += buffer.getShort();
            }

            mono[frame] = sum / channels / 32768.0;
        }

        return mono;
    }

    /** Windowed sinc: a low-pass at the lower of the two Nyquist rates, then sampled at the new rate. */
    private static double[] resample(double[] in, double inRate) {
        if (inRate == RATE) {
            return in;
        }

        double ratio = RATE / inRate;
        double cutoff = 0.5 * Math.min(1.0, ratio) * CUTOFF_MARGIN;
        int halfWidth = (int) Math.ceil(KERNEL_CROSSINGS / (2.0 * cutoff));
        double[] out = new double[(int) Math.floor(in.length * ratio)];
        for (int n = 0; n < out.length; n++) {
            out[n] = interpolate(in, n / ratio, cutoff, halfWidth);
        }

        return out;
    }

    private static double interpolate(double[] in, double position, double cutoff, int halfWidth) {
        int center = (int) Math.floor(position);
        double sum = 0.0;
        for (int i = center - halfWidth + 1; i <= center + halfWidth; i++) {
            if (i >= 0 && i < in.length) {
                double distance = i - position;
                double window = 0.5 + 0.5 * Math.cos(Math.PI * distance / halfWidth);
                sum += in[i] * 2.0 * cutoff * sinc(2.0 * cutoff * distance) * window;
            }
        }

        return sum;
    }

    private static double sinc(double x) {
        if (x == 0.0) {
            return 1.0;
        }

        return Math.sin(Math.PI * x) / (Math.PI * x);
    }

    /** A short fade in and a slightly longer fade out, so that a recording cut abruptly does not click. */
    private static double[] softEdges(double[] in) {
        double[] out = in.clone();
        int fadeIn = Math.min(out.length / 2, (int) Math.round(FADE_IN_SECONDS * RATE));
        int fadeOut = Math.min(out.length / 2, (int) Math.round(FADE_OUT_SECONDS * RATE));
        for (int i = 0; i < fadeIn; i++) {
            out[i] *= (double) i / fadeIn;
        }

        for (int i = 0; i < fadeOut; i++) {
            out[out.length - 1 - i] *= (double) i / fadeOut;
        }

        return out;
    }

    private static double[] concat(double[]... parts) {
        int length = 0;
        for (double[] part : parts) {
            length += part.length;
        }

        double[] all = new double[length];
        int at = 0;
        for (double[] part : parts) {
            System.arraycopy(part, 0, all, at, part.length);
            at += part.length;
        }

        return all;
    }

    /** Low-pitched noise (white noise through a one-pole low-pass) with a root mean square of [rms]. */
    private static double[] lowNoise(int length, double rms) {
        Random random = new Random(NOISE_SEED);
        double[] noise = new double[length];
        double previous = 0.0;
        for (int i = 0; i < length; i++) {
            previous = NOISE_LOW_PASS * previous + (1.0 - NOISE_LOW_PASS) * random.nextGaussian();
            noise[i] = previous;
        }

        double scale = rms / rms(noise);
        for (int i = 0; i < length; i++) {
            noise[i] *= scale;
        }

        return noise;
    }

    private static double[] roomNoise(int length) {
        return lowNoise(length, Math.pow(10.0, ROOM_NOISE_DB / 20.0));
    }

    private static double[] withNoise(double[] speech, double snrDb) {
        double[] noise = lowNoise(speech.length, rms(speech) / Math.pow(10.0, snrDb / 20.0));
        double[] mixed = new double[speech.length];
        for (int i = 0; i < speech.length; i++) {
            mixed[i] = speech[i] + noise[i];
        }

        return mixed;
    }

    private static double rms(double[] samples) {
        if (samples.length == 0) {
            return 0.0;
        }

        double sum = 0.0;
        for (double sample : samples) {
            sum += sample * sample;
        }

        return Math.sqrt(sum / samples.length);
    }

    private static void writeWav(double[] samples, Path output) throws IOException {
        double peak = 0.0;
        for (double sample : samples) {
            peak = Math.max(peak, Math.abs(sample));
        }

        double gain = peak > PEAK_LIMIT ? PEAK_LIMIT / peak : 1.0;
        int dataBytes = samples.length * 2;
        ByteBuffer wav = ByteBuffer.allocate(HEADER_BYTES + dataBytes).order(ByteOrder.LITTLE_ENDIAN);
        wav.put(new byte[] {'R', 'I', 'F', 'F'}).putInt(HEADER_BYTES - 8 + dataBytes);
        wav.put(new byte[] {'W', 'A', 'V', 'E', 'f', 'm', 't', ' '}).putInt(16);
        wav.putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) BITS);
        wav.put(new byte[] {'d', 'a', 't', 'a'}).putInt(dataBytes);
        for (double sample : samples) {
            wav.putShort((short) Math.round(Math.max(-1.0, Math.min(1.0, sample * gain)) * 32767.0));
        }

        Files.write(output, wav.array());
        System.out.printf("%s: %.1f s, %d bytes%n", output, samples.length / (double) RATE, wav.capacity());
    }

    private static class Problem extends RuntimeException {
        Problem(String message) {
            super(message);
        }
    }
}
