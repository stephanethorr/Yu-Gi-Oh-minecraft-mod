import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;

/** CI : capture PNG → JPEG réduit (960 px de large), pour la recopier dans le journal. Usage : java ShotToJpeg.java in.png out.jpg */
public class ShotToJpeg {
    public static void main(String[] a) throws Exception {
        BufferedImage src = ImageIO.read(new File(a[0]));
        int w = Math.min(960, src.getWidth()), h = src.getHeight() * w / src.getWidth();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        out.getGraphics().drawImage(src.getScaledInstance(w, h, Image.SCALE_SMOOTH), 0, 0, null);
        var writer = ImageIO.getImageWritersByFormatName("jpg").next();
        var param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(0.8f);
        try (var ios = ImageIO.createImageOutputStream(new File(a[1]))) {
            writer.setOutput(ios);
            writer.write(null, new IIOImage(out, null, null), param);
        }
    }
}
