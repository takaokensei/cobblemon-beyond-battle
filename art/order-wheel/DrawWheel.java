import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

// From the project root: java art/order-wheel/DrawWheel.java
// Five 176px frames: idle, then highlight north, east, south, west.
class DrawWheel {
    public static void main(String[] args) throws Exception {
        var atlas = new BufferedImage(176, 880, BufferedImage.TYPE_INT_ARGB);
        for (int frame = 0; frame < 5; frame++) {
            for (int y = 0; y < 176; y++) {
                for (int x = 0; x < 176; x++) {
                    atlas.setRGB(x, frame * 176 + y, pixel(x - 87.5, y - 87.5, frame));
                }
            }
        }
        ImageIO.write(atlas, "png", new File("src/main/resources/assets/companions/textures/gui/order_wheel.png"));
    }

    private static int pixel(double x, double y, int frame) {
        double r = Math.hypot(x, y);
        double gap = Math.abs(x) - Math.abs(y);
        if (r < 25 || r >= 87 || Math.abs(gap) < 2) return 0;
        int sector = gap > 0 ? (x > 0 ? 2 : 4) : (y > 0 ? 3 : 1);
        boolean focus = frame == sector;
        double edge = Math.min(Math.min(r - 25, 87 - r), (Math.abs(gap) - 2) / Math.sqrt(2));
        if (edge < 1) return 0xff081425;
        if (edge < 2) return focus ? 0xffffe499 : 0xff65999f;
        if (edge < 4 && focus) return 0xffe5a450;
        double offset = Math.min(Math.abs(x), Math.abs(y));
        if (r > 80 && offset < 13 || Math.abs(r - 32) + offset < 4)
            return focus ? 0xffffe499 : 0xff72e0d0;
        if (r > 79) return focus ? 0xff755231 : 0xf2112435;
        return focus ? 0xf91a5964 : 0xec14273c;
    }
}
