package client.data;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import common.dataclasses.UserFull;
import common.dataclasses.UserLight;
import common.dataclasses.VideoFull;

import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;

/**
 * Class that save client data on user's computer
 *
 * @author Lucas Dompnier
 * @version 3.0
 */
public class ProfileSaver {

    private static final String VIDEOS_DIR = "videos";
    private static final int BUFFER_SIZE = 8192;

    static final String user_dir = getAppDataDirectory().toString();
    static final String profile_dir = Path.of(user_dir, "profile").toString();

    Path getUserVideosDirectory(UserFull user) {
        if (user == null || user.getSharedInfo() == null || user.getSharedInfo().getUuid() == null) {
            throw new IllegalStateException("Cannot resolve videos directory without a connected user");
        }
        return Path.of(profile_dir, user.getSharedInfo().getUuid().toString(), VIDEOS_DIR);
    }

    /**
     * Find the folder where the app stores its data, depending on the operating system:
     * Windows: %USERPROFILE%\AppData\Local\Utube
     * macOS:   ~/Library/Application Support/Utube
     * Linux:   $XDG_DATA_HOME/Utube, or ~/.local/share/Utube if XDG_DATA_HOME is not set
     * @return path of the app data directory
     */
    static Path getAppDataDirectory() {
        String home = System.getProperty("user.home");
        String os = System.getProperty("os.name", "").toLowerCase();

        if (os.contains("win")) {
            return Path.of(home, "AppData", "Local", "Utube");
        }
        if (os.contains("mac")) {
            return Path.of(home, "Library", "Application Support", "Utube");
        }
        // Linux and other Unix-like systems follow the XDG Base Directory specification
        String xdg_data_home = System.getenv("XDG_DATA_HOME");
        if (xdg_data_home != null && !xdg_data_home.isBlank()) {
            return Path.of(xdg_data_home, "Utube");
        }
        return Path.of(home, ".local", "share", "Utube");
    }

    /**
     * Convert a zip file that contains a profile into a usable UserFull
     *
     * @param source_path the zip file that contains the profile
     * @return the user retrieved
     */
    public UserFull importProfile(String source_path) {
        createDirectory(profile_dir);
        UserFull user;
        try (ZipFile zip_file = new ZipFile(source_path)) {
            String root_folder = zip_file.stream()
                    .map(ZipEntry::getName)
                    .filter(name -> name.endsWith("/user.ser"))
                    .map(name -> {
                        int slash = name.indexOf('/');
                        return slash > 0 ? name.substring(0, slash) : "";
                    })
                    .filter(folder -> !folder.isBlank())
                    .findFirst()
                    .orElseThrow(() -> new IOException("Invalid profile archive: missing user.ser"));

            unzip(source_path, profile_dir);

            String imported_dir = Path.of(profile_dir, root_folder).toString();
            user = restoreUniqueProfile(imported_dir);
            remapImportedPaths(user, imported_dir);
            saveProfile(user);
        } catch (IOException ex) {
            throw new RuntimeException(ex);
        }
        return user;
    }

    // Method to unzip files
    public static void unzip(String zip_file, String dest_folder) throws IOException {
        Path dest_root = Path.of(dest_folder).toAbsolutePath().normalize();
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zip_file))) {
            ZipEntry entry;
            byte[] buffer = new byte[BUFFER_SIZE];
            while ((entry = zis.getNextEntry()) != null) {
                Path target_path = dest_root.resolve(entry.getName()).normalize();
                if (!target_path.startsWith(dest_root)) {
                    throw new IOException("Invalid zip entry path: " + entry.getName());
                }

                if (entry.isDirectory()) {
                    Files.createDirectories(target_path);
                } else {
                    if (target_path.getParent() != null) {
                        Files.createDirectories(target_path.getParent());
                    }
                    try (FileOutputStream fos = new FileOutputStream(target_path.toFile())) {
                        int length;
                        while ((length = zis.read(buffer)) > 0) {
                            fos.write(buffer, 0, length);
                        }
                    }
                }
            }
        }
    }

    /**
     * Create a zip file based on a user profile
     * @param destination_path path of the zip file
     * @param user the user to zip
     */
    public void exportProfile(String destination_path, UserFull user) {
        if (user == null || user.getSharedInfo() == null) {
            throw new IllegalArgumentException("Cannot export an empty profile");
        }
        // save the profile before export it
        saveProfile(user);

        String user_uuid = user.getSharedInfo().getUuid().toString();
        String user_profile_directory = Path.of(profile_dir, user_uuid).toString();
        String zip_file = Path.of(destination_path, "exported_profile_" + user_uuid + ".zip").toString();

        try {
            zipProfileWithVideos(user_profile_directory, zip_file, user.getUploadedVideos());
            DataClientCore.getLogger().log(INFO,"Folder successfully zipped!");
        } catch (IOException ex) {
            DataClientCore.getLogger().log(ERROR, "Folder can't be zipped!", ex);
            throw new RuntimeException("Folder can't be zipped!", ex);
        }
    }

    /**
     * Method to zip a folder and its contents
     * @param source_folder_path Path of the source folder
     * @param zip_file_path Path of the destination ZIP file
     * @throws IOException If an I/O error occurs
     */
    public static void zipFolder(String source_folder_path, String zip_file_path) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(zip_file_path);
             ZipOutputStream zip_out = new ZipOutputStream(fos)) {
            File source_folder = new File(source_folder_path);
            zipFiles(source_folder, source_folder.getName(), zip_out, false);
        }
    }

    private static void zipProfileWithVideos(String source_folder_path, String zip_file_path, Map<UUID, VideoFull> videos) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(zip_file_path);
             ZipOutputStream zip_out = new ZipOutputStream(fos)) {
            File source_folder = new File(source_folder_path);
            String root_name = source_folder.getName();
            // Skip any previously imported videos subfolder so re-exporting never creates duplicate entries
            zipFiles(source_folder, root_name, zip_out, true);
            zipVideos(root_name, videos, zip_out);
        }
    }

    private static void zipVideos(String root_name, Map<UUID, VideoFull> videos, ZipOutputStream zip_out) throws IOException {
        if (videos == null || videos.isEmpty()) {
            return;
        }
        // Media files are already compressed, so avoid wasting CPU recompressing them
        zip_out.setLevel(Deflater.NO_COMPRESSION);
        for (Map.Entry<UUID, VideoFull> entry : videos.entrySet()) {
            UUID video_id = entry.getKey();
            VideoFull video = entry.getValue();
            if (video_id == null || video == null || video.getFilePath() == null) {
                continue;
            }
            File video_file = new File(video.getFilePath());
            if (!video_file.isFile()) {
                DataClientCore.getLogger().log(ERROR, "Skipping missing video during export: " + video.getFilePath());
                continue;
            }
            String entry_name = root_name + "/" + VIDEOS_DIR + "/" + exportedVideoFileName(video_id, video);
            writeFileToZip(video_file, entry_name, zip_out);
        }
    }

    /**
     * Recursive method to add files and directories to the ZIP file
     * @param file_to_zip The file or directory to be added
     * @param file_name The name of the file or directory
     * @param zip_out The ZipOutputStream to write to
     * @throws IOException If an I/O error occurs
     */
    private static void zipFiles(File file_to_zip, String file_name, ZipOutputStream zip_out, boolean skip_videos_dir) throws IOException {
        if (file_to_zip.isHidden()) {
            return;
        }
        if (file_to_zip.isDirectory()) {
            if (file_name.endsWith("/")) {
                zip_out.putNextEntry(new ZipEntry(file_name));
                zip_out.closeEntry();
            } else {
                zip_out.putNextEntry(new ZipEntry(file_name + "/"));
                zip_out.closeEntry();
            }
            File[] children = file_to_zip.listFiles();
            if (children != null) {
                for (File child_file : children) {
                    if (skip_videos_dir && child_file.isDirectory() && VIDEOS_DIR.equals(child_file.getName())) {
                        continue;
                    }
                    zipFiles(child_file, file_name + "/" + child_file.getName(), zip_out, skip_videos_dir);
                }
            }
            return;
        }
        writeFileToZip(file_to_zip, file_name, zip_out);
    }

    private static void writeFileToZip(File file_to_zip, String entry_name, ZipOutputStream zip_out) throws IOException {
        try (FileInputStream fis = new FileInputStream(file_to_zip)) {
            zip_out.putNextEntry(new ZipEntry(entry_name));
            byte[] bytes = new byte[BUFFER_SIZE];
            int length;
            while ((length = fis.read(bytes)) >= 0) {
                zip_out.write(bytes, 0, length);
            }
            zip_out.closeEntry();
        }
    }

    /**
     * Create a directory in user's computer
     * @param directory_path: path of the directory
     */
    public boolean createDirectory(String directory_path){
        // Defining the directory of the app
        File directory = new File(directory_path);
        // Attempt to create the directory and its parents
        return directory.mkdirs();
    }

    /**
     * Save the profile of the user in his computer
     * @param user: user object to save
     */
    public void saveProfile(UserFull user){

        // Creating the base directory if not exists
        String base_directory = user_dir;
        if (createDirectory(base_directory)) {
            DataClientCore.getLogger().log(INFO,"Directory created successfully at: " + base_directory);
        } else {
            DataClientCore.getLogger().log(INFO,"Failed to create directory. It may already exist at: " + base_directory);
        }

        // Creating the profile directory if not exists
        String profile_directory = profile_dir;
        if (createDirectory(profile_directory)) {
            DataClientCore.getLogger().log(INFO,"Profile directory created successfully at: " + profile_directory);
        } else {
            DataClientCore.getLogger().log(INFO,"Failed to create profile directory. It may already exist at: " + profile_directory);
        }

        // Creating the user profile directory if not exists
        String user_profile_directory = Path.of(profile_dir, user.getSharedInfo().getUuid().toString()).toString();
        if (createDirectory(user_profile_directory)) {
            DataClientCore.getLogger().log(INFO,"Profile directory created successfully at: " + user_profile_directory);
        } else {
            DataClientCore.getLogger().log(INFO,"Failed to create profile directory. It may already exist at: " + user_profile_directory);
        }

        // Copy the avatar to the directory
        String avatar_path = user.getSharedInfo().getAvatarPath();
        if (avatar_path != null) {
            File avatar_file = new File(avatar_path);
            String new_avatar_path = Path.of(user_profile_directory, avatar_file.getName()).toString();
            try {
                Files.copy(Path.of(avatar_path),
                        Path.of(new_avatar_path),
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            user.getSharedInfo().setAvatarPath(new_avatar_path);
        }

        // Saving the user into a file
        FileOutputStream fos;
        try {
            fos = new FileOutputStream(Path.of(user_profile_directory, "user.ser").toFile());
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
        ObjectOutputStream oos;
        try {
            oos = new ObjectOutputStream(fos);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        try {
            oos.writeObject(user);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        // closing stream
        try {
            oos.close();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

    }

    public static void deleteDirectory(File file)
    {
        File[] files = file.listFiles();

        // Check whether the directory can be accessed
        if (files == null) {
            return;
        }

        // Traverse all files and subdirectories
        for (File subfile : files) {

            // If it is a subdirectory, recursively delete
            // its contents
            if (subfile.isDirectory()) {
                deleteDirectory(subfile);
            }

            // Delete the file or empty directory
            if(subfile.delete()){
                DataClientCore.getLogger().log(INFO,subfile.getName() + "successfully deleted");
            }
        }
        if(file.delete()){
            DataClientCore.getLogger().log(INFO,file.getName() + "successfully deleted");
        }
    }

    /**
     * Delete file profile with the user
     * @param user: the user to delete
     */
    public void deleteProfile(UserLight user) {
        // Delete the user's directory
        deleteDirectory(Path.of(profile_dir, user.getUuid().toString()).toFile());
    }

    /**
     * Lists all the files in a directory
     * @param dir : directory where we want to list the files
     * @return set of the name of the files
     */
    public Set<String> listDirectory(String dir) {
        File[] files = new File(dir).listFiles();
        if (files == null) {
            return new HashSet<>();
        }
        return Stream.of(files)
                .filter(File::isDirectory)
                .map(File::getAbsolutePath)
                .collect(Collectors.toSet());
    }

    public UserFull restoreUniqueProfile(String dir_name){
        // Open the file
        FileInputStream fis;
        try {
            fis = new FileInputStream(Path.of(dir_name, "user.ser").toFile());
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
        ObjectInputStream ois;
        try {
            ois = new ObjectInputStream(fis);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        // Convert the file into usable UserFull object
        UserFull user_parsed;
        try {
            user_parsed = (UserFull)ois.readObject(); // down-casting object
        } catch (IOException | ClassNotFoundException e) {
            throw new RuntimeException(e);
        }

        // set manually the avatar image
        String avatar_path = user_parsed.getSharedInfo().getAvatarPath();
        if (avatar_path != null) {
            if (!Files.isRegularFile(Path.of(avatar_path))) {
                Path local_avatar = Path.of(dir_name, extractFileName(avatar_path));
                if (Files.isRegularFile(local_avatar)) {
                    avatar_path = local_avatar.toString();
                    user_parsed.getSharedInfo().setAvatarPath(avatar_path);
                }
            }
            user_parsed.getSharedInfo().setAvatar(avatar_path);
        }

        // Closing stream
        try {
            ois.close();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        return user_parsed;
    }

    private void remapImportedPaths(UserFull user, String imported_dir) {
        if (user == null) {
            return;
        }
        if (user.getSharedInfo() != null && user.getSharedInfo().getAvatarPath() != null) {
            String avatar_name = extractFileName(user.getSharedInfo().getAvatarPath());
            Path local_avatar = Path.of(imported_dir, avatar_name);
            if (Files.isRegularFile(local_avatar)) {
                user.getSharedInfo().setAvatarPath(local_avatar.toString());
                user.getSharedInfo().setAvatar(local_avatar.toString());
            } else if (!Files.isRegularFile(Path.of(user.getSharedInfo().getAvatarPath()))) {
                user.getSharedInfo().setAvatarPath(null);
            }
        }
        Map<UUID, VideoFull> videos = user.getUploadedVideos();
        if (videos != null) {
            for (Map.Entry<UUID, VideoFull> entry : videos.entrySet()) {
                UUID video_id = entry.getKey();
                VideoFull video = entry.getValue();
                if (video_id == null || video == null) {
                    continue;
                }
                Path local_video = Path.of(imported_dir, VIDEOS_DIR, exportedVideoFileName(video_id, video));
                if (Files.isRegularFile(local_video)) {
                    video.setFilePath(local_video.toString());
                }
            }
        }
    }

    private static String extractFileName(String path) {
        if (path == null) {
            return "";
        }
        int last_slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return last_slash >= 0 ? path.substring(last_slash + 1) : path;
    }

    private static String exportedVideoFileName(UUID video_id, VideoFull video) {
        if (video.getVideoFormat() != null) {
            return video_id + "." + video.getVideoFormat();
        }
        String file_name = extractFileName(video.getFilePath());
        int dot = file_name.lastIndexOf('.');
        String extension = dot >= 0 ? file_name.substring(dot) : "";
        return video_id + extension;
    }

    /**
     * Restore all the profile that's on the user's computer
     * @return Set of the UserFull restored
     */
    public Set<UserFull> restoreProfile(){

        String base_directory = user_dir;
        if (createDirectory(base_directory)) {
            DataClientCore.getLogger().log(INFO,"UTube home directory created successfully at: " + base_directory);
        } else {
            DataClientCore.getLogger().log(INFO,"Failed to create UTube home directory. It may already exist at: " + base_directory);
        }

        String profile_directory = profile_dir;
        if (createDirectory(profile_directory)) {
            DataClientCore.getLogger().log(INFO,"Profile directory created successfully at: " + profile_directory);
        } else {
            DataClientCore.getLogger().log(INFO,"Failed to create profile directory. It may already exist at: " + profile_directory);
        }

        Set<UserFull> users;
        users = listDirectory(profile_directory).stream().map(this::restoreUniqueProfile).collect(Collectors.toSet());

        // List all the profile files

        return users;
    }

}
