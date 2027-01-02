package tz.ac.atc.lms.admin;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Service;

@Service
public class AdminMfaQrCodeService {
    private static final int IMAGE_SIZE = 256;

    public String dataUri(String authenticatorUri) {
        if (authenticatorUri == null || authenticatorUri.isBlank())
            throw new IllegalArgumentException("An authenticator URI is required");
        try {
            var matrix =
                    new QRCodeWriter()
                            .encode(
                                    authenticatorUri,
                                    BarcodeFormat.QR_CODE,
                                    IMAGE_SIZE,
                                    IMAGE_SIZE);
            BufferedImage image =
                    new BufferedImage(IMAGE_SIZE, IMAGE_SIZE, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < IMAGE_SIZE; y++) {
                for (int x = 0; x < IMAGE_SIZE; x++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0xff111750 : 0xffffffff);
                }
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!ImageIO.write(image, "png", output))
                throw new IllegalStateException("PNG encoding is unavailable");
            return "data:image/png;base64,"
                    + Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (WriterException | IOException exception) {
            throw new IllegalStateException(
                    "Could not create the authenticator QR code", exception);
        }
    }
}
