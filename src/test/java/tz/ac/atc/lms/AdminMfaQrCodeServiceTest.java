package tz.ac.atc.lms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.common.HybridBinarizer;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import tz.ac.atc.lms.admin.AdminMfaQrCodeService;

class AdminMfaQrCodeServiceTest {
    private final AdminMfaQrCodeService qrCodes = new AdminMfaQrCodeService();

    @Test
    void generatedQrIsLocalPngAndEncodesTheExactAuthenticatorUri() throws Exception {
        String uri =
                "otpauth://totp/ATC%20Learning:admin%40example.com?secret=SECRET&issuer=ATC%20Learning";

        String dataUri = qrCodes.dataUri(uri);

        assertTrue(dataUri.startsWith("data:image/png;base64,"));
        byte[] png =
                Base64.getDecoder().decode(dataUri.substring("data:image/png;base64,".length()));
        var image = ImageIO.read(new ByteArrayInputStream(png));
        String decoded =
                new MultiFormatReader()
                        .decode(
                                new BinaryBitmap(
                                        new HybridBinarizer(new ImageLuminanceSource(image))))
                        .getText();
        assertEquals(uri, decoded);
    }

    private static final class ImageLuminanceSource extends LuminanceSource {
        private final byte[] luminances;

        private ImageLuminanceSource(java.awt.image.BufferedImage image) {
            super(image.getWidth(), image.getHeight());
            luminances = new byte[image.getWidth() * image.getHeight()];
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int color = image.getRGB(x, y);
                    luminances[y * image.getWidth() + x] =
                            (byte)
                                    (((color >> 16 & 0xff) + (color >> 8 & 0xff) + (color & 0xff))
                                            / 3);
                }
            }
        }

        @Override
        public byte[] getRow(int y, byte[] row) {
            int width = getWidth();
            if (row == null || row.length < width) row = new byte[width];
            System.arraycopy(luminances, y * width, row, 0, width);
            return row;
        }

        @Override
        public byte[] getMatrix() {
            return luminances.clone();
        }
    }
}
