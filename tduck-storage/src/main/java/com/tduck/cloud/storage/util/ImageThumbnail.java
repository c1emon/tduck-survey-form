package com.tduck.cloud.storage.util;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.regex.Pattern;

public final class ImageThumbnail {
    public static final String SUFFIX = ".thumb.jpg";
    private static final Pattern IMAGE = Pattern.compile("(?i)\\.(jpe?g|png|gif|bmp)$");
    private static final int EDGE = 240;

    private ImageThumbnail() {}

    public static boolean supports(String path) {
        return IMAGE.matcher(path).find() && !path.endsWith(SUFFIX);
    }

    // Read only the first frame. Bound the input and subsample before allocating the output raster.
    public static byte[] create(InputStream input) throws IOException {
        try (MemoryCacheImageInputStream stream = new MemoryCacheImageInputStream(input)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) {
                throw new IOException("Unrecognized image");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                int edge = Math.max(width, height);
                if (width <= 0 || height <= 0 || edge > 20000 || (long) width * height > 64000000L) {
                    throw new IOException("Unsupported image dimensions");
                }
                ImageReadParam params = reader.getDefaultReadParam();
                int sample = Math.max(1, edge / (2 * EDGE));
                params.setSourceSubsampling(sample, sample, 0, 0);
                BufferedImage source = reader.read(0, params);
                double scale = Math.min(1.0, (double) EDGE / edge);
                int w = Math.max(1, (int) Math.round(width * scale));
                int h = Math.max(1, (int) Math.round(height * scale));
                BufferedImage target = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = target.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(source, 0, 0, w, h, Color.WHITE, null);
                } finally {
                    g.dispose();
                }
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                if (!ImageIO.write(target, "jpg", bytes)) {
                    throw new IOException("JPEG writer unavailable");
                }
                return bytes.toByteArray();
            } finally {
                reader.dispose();
            }
        }
    }
}
