import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.awt.Color;

public class SpriteSlicer {
    public static void main(String[] args) {
        if (args.length < 1) {
            System.out.println("Usage: java SpriteSlicer.java <path_to_nanobanana_image.png>");
            System.exit(1);
        }

        File imageFile = new File(args[0]);
        if (!imageFile.exists()) {
            System.out.println("File not found: " + args[0]);
            System.exit(1);
        }

        try {
            System.out.println("Loading image: " + args[0] + "...");
            BufferedImage img = ImageIO.read(imageFile);
            if (img == null) {
                System.out.println("Failed to read image. Ensure it is a valid format.");
                System.exit(1);
            }

            int cols = 4;
            int rows = 3;
            int cellW = img.getWidth() / cols;
            int cellH = img.getHeight() / rows;

            System.out.println("Image size: " + img.getWidth() + "x" + img.getHeight() + ". Slicing into " + cellW + "x" + cellH + " squares...");

            String[] names = {
                "ic_attacker.png", "ic_builder.png", "ic_cannon.png", "ic_death.png",
                "ic_upgrader.png", "ic_wall.png", "ic_arrow.png", "ic_cannonball.png",
                "ic_builder_anim.png", "ic_death_anim.png", "ic_aura.png", "empty.png"
            };

            String outputDirStr = "app/src/main/res/drawable";
            File outputDir = new File(outputDirStr);
            if (!outputDir.exists()) {
                System.out.println("Output directory not found. Please run this script from the root of the BreachTheWall project.");
                System.exit(1);
            }

            // A color distance tolerance to handle AI artifacts / anti-aliasing
            double tolerance = 130.0;

            int index = 0;
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    if (index >= names.length) break;

                    String fileName = names[index];
                    if (!fileName.equals("empty.png")) {
                        // Create a new ARGB image for transparency
                        BufferedImage cropped = new BufferedImage(cellW, cellH, BufferedImage.TYPE_INT_ARGB);
                        cropped.getGraphics().drawImage(img, 0, 0, cellW, cellH, c * cellW, r * cellH, (c + 1) * cellW, (r + 1) * cellH, null);

                        // We assume the top-left pixel is the background color we want to remove
                        int bgRgb = cropped.getRGB(0, 0);
                        Color bgColor = new Color(bgRgb, true);

                        // Iterate through all pixels and make background colors fully transparent
                        for (int y = 0; y < cellH; y++) {
                            for (int x = 0; x < cellW; x++) {
                                int pixelRgb = cropped.getRGB(x, y);
                                Color p = new Color(pixelRgb, true);
                                
                                if (p.getAlpha() > 0) { // Only process if it has some opacity
                                    double dist = Math.sqrt(Math.pow(p.getRed() - bgColor.getRed(), 2) + 
                                                            Math.pow(p.getGreen() - bgColor.getGreen(), 2) + 
                                                            Math.pow(p.getBlue() - bgColor.getBlue(), 2));
                                    
                                    if (dist < tolerance) {
                                        // Replace with a fully transparent pixel
                                        cropped.setRGB(x, y, 0x00000000);
                                    }
                                }
                            }
                        }

                        File destPath = new File(outputDir, fileName);
                        ImageIO.write(cropped, "png", destPath);
                        System.out.println("Saved: " + fileName + " to res/drawable (Background Removed)");
                    }
                    index++;
                }
            }

            System.out.println("Successfully extracted and replaced all 11 sprites!");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
