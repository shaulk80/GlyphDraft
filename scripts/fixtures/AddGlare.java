import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * Paints a synthetic glare patch onto a photo fixture: a soft elliptical spot in the middle of the picture that washes
 * ink and paper towards white, as a lamp reflected in the page does. A phone evens real glare out, so the `glare`
 * photos are made from the `plain` ones. The same input gives the same output.
 *
 * Run from the repository root: java scripts/fixtures/AddGlare.java &lt;plain.jpg&gt; &lt;output.jpg&gt;
 */
public class AddGlare {
    /** How far a pixel in the middle of the patch is moved towards white: 1 would leave nothing to read. */
    private static final double STRENGTH = 0.9;

    /** The half axes of the patch, as parts of the width and the height of the picture. */
    private static final double HALF_WIDTH = 0.18;
    private static final double HALF_HEIGHT = 0.35;

    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("Usage: java scripts/fixtures/AddGlare.java <plain.jpg> <output.jpg>");
            System.exit(2);
        }

        Path input = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();
        if (input.equals(output)) {
            System.err.println("The output must not be the input: the original would be lost.");
            System.exit(2);
        }

        try {
            if (!addGlare(input, output)) {
                System.exit(1);
            }
        } catch (IOException e) {
            System.err.println("The glare could not be added to " + input + ": " + e);
            System.exit(1);
        }
    }

    private static boolean addGlare(Path input, Path output) throws IOException {
        BufferedImage image = ImageIO.read(input.toFile());
        if (image == null) {
            System.err.println("Not an image this tool can read (JPEG or PNG): " + input);
            return false;
        }

        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                image.setRGB(x, y, towardsWhite(image.getRGB(x, y), glareAt(image, x, y)));
            }
        }

        Files.createDirectories(output.getParent());
        Files.deleteIfExists(output);
        // The writer adds no metadata of its own beyond the JFIF header.
        if (!ImageIO.write(image, "jpg", output.toFile())) {
            System.err.println("No JPEG writer is available for " + output);
            return false;
        }

        System.out.printf("%s: %d x %d, %d KB%n", output.getFileName(), image.getWidth(), image.getHeight(), Files.size(output) / 1024);
        return true;
    }

    /** From [STRENGTH] in the middle to nothing outside, flat on top and soft at the rim. */
    private static double glareAt(BufferedImage image, int x, int y) {
        double dx = (x - image.getWidth() / 2.0) / (image.getWidth() * HALF_WIDTH);
        double dy = (y - image.getHeight() / 2.0) / (image.getHeight() * HALF_HEIGHT);
        double squared = dx * dx + dy * dy;
        return STRENGTH * Math.exp(-squared * squared);
    }

    private static int towardsWhite(int rgb, double amount) {
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int channel = (rgb >> shift) & 0xFF;
            result |= (int) Math.round(channel + (255 - channel) * amount) << shift;
        }

        return result;
    }
}
