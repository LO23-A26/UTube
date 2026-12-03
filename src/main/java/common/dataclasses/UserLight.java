package common.dataclasses;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.Serial;
import java.io.Serializable;
import java.util.UUID;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/**
 * @author Lucas Dompnier, Kilian Lagrevol
 * @version 4.0
 */
public class UserLight implements Serializable {
    // Explicit serialVersion of the class for serialization
    @Serial
    private static final long serialVersionUID = 2367352796630647666L;
    private static final int AVATAR_MAX_SIZE = 128;

    private UUID uuid;
    private String pseudo;
    private transient BufferedImage avatar;
    private byte[] avatar_bytes;
    private String avatar_path;

    public UserLight(UUID uuid, String pseudo, String avatar_path) {
        this.pseudo = pseudo;
        this.uuid = uuid;
        this.avatar_path = avatar_path;
        setAvatar(avatar_path);
    }

    public UserLight(String pseudo, String avatar_path) {
        this.pseudo = pseudo;
        this.uuid = this.generateUuid();
        this.avatar_path = avatar_path;
        setAvatar(avatar_path);
    }

    public UserLight(String pseudo) {
        this.pseudo = pseudo;
        this.uuid = this.generateUuid();
    }

    @Override
    public String toString() {
        return "UserLight{" +
                "uuid=" + uuid +
                ", pseudo='" + pseudo + '\'' +
                ", avatar_path='" + avatar_path + '\'' +
                '}';
    }

    public BufferedImage getAvatar() {
        return avatar;
    }

    public byte[] getAvatarBytes() {
        return avatar_bytes;
    }

    /**
     * Find the file with the path and put it in the avatar field
     *
     * @param avatar_path: path to the avatar image on the user's computer
     */
    public void setAvatar(String avatar_path) {
        if (avatar_path == null || avatar_path.isBlank()) {
            this.avatar = null;
            this.avatar_bytes = null;
            return;
        }
        try {
            // Load the image and keep a compact PNG thumbnail so UserLight stays lightweight over the network
            BufferedImage loaded = ImageIO.read(new File(avatar_path));
            if (loaded == null) {
                this.avatar = null;
                this.avatar_bytes = null;
                return;
            }
            this.avatar = loaded;
            BufferedImage thumbnail = createThumbnail(loaded);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(thumbnail, "png", out);
            this.avatar_bytes = out.toByteArray();
        } catch (Exception e) {
            this.avatar = null;
            this.avatar_bytes = null;
            System.err.print("Error loading image: " + e.getMessage());
        }
    }

    private static BufferedImage createThumbnail(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int crop_size = Math.min(width, height);
        int crop_x = (width - crop_size) / 2;
        int crop_y = (height - crop_size) / 2;
        int target_size = Math.min(crop_size, AVATAR_MAX_SIZE);

        BufferedImage thumbnail = new BufferedImage(target_size, target_size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = thumbnail.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(source, 0, 0, target_size, target_size,
                crop_x, crop_y, crop_x + crop_size, crop_y + crop_size, null);
        graphics.dispose();
        return thumbnail;
    }

    /**
     * Generate a UUID with function from java.util.UUID
     * @return the UUID generated
     */
    public UUID generateUuid() {
        return UUID.randomUUID();
    }

    public UUID getUuid() {
        return uuid;
    }

    public void setUuid(UUID uuid) {
        this.uuid = uuid;
    }

    public String getPseudo() {
        return pseudo;
    }

    public void setPseudo(String pseudo) {
        this.pseudo = pseudo;
    }

    public String getAvatarPath(){return avatar_path;}

    public void setAvatarPath(String avatar_path){
        this.avatar_path = avatar_path;
    }
}
