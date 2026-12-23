package net.tfassbender.checklist.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import net.tfassbender.checklist.model.CheckList;
import net.tfassbender.checklist.model.User;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@ApplicationScoped
public class FileStorageService {

    private static final Pattern USERNAME = Pattern.compile("[a-zA-Z0-9_]+");
    private static final Pattern LIST_ID = Pattern.compile("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

    @ConfigProperty(name = "checklist.data.dir", defaultValue = "data")
    String dataDir;

    private final ObjectMapper objectMapper;

    public FileStorageService() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
    }

    @PostConstruct
    void init() {
        try {
            Files.createDirectories(Path.of(dataDir, "users"));
        } catch (IOException e) {
            throw new RuntimeException("Failed to create data directory", e);
        }
    }

    private Path getUserDir(String username) {
        return Path.of(dataDir, "users", sanitizeUsername(username));
    }

    private Path getUserFile(String username) {
        return getUserDir(username).resolve("user.json");
    }

    private Path getListsDir(String username) {
        return getUserDir(username).resolve("lists");
    }

    private Path getListFile(String username, String listId) {
        return getListsDir(username).resolve(listId + ".json");
    }

    /** The id comes from the URL and becomes a file name, so anything but a UUID could leave the user's directory. */
    private static boolean isValidListId(String listId) {
        return listId != null && LIST_ID.matcher(listId).matches();
    }

    static boolean isValidUsername(String username) {
        return USERNAME.matcher(username).matches();
    }

    private String sanitizeUsername(String username) {
        if (username == null || username.isEmpty()) {
            throw new IllegalArgumentException("Username cannot be empty");
        }
        if (!isValidUsername(username)) {
            throw new IllegalArgumentException("Username can only contain letters, numbers, and underscores");
        }
        return username.toLowerCase();
    }

    public boolean userExists(String username) {
        return Files.exists(getUserFile(username));
    }

    public void saveUser(User user) throws IOException {
        Path userDir = getUserDir(user.getUsername());
        Files.createDirectories(userDir);
        Files.createDirectories(getListsDir(user.getUsername()));
        AtomicFiles.write(getUserFile(user.getUsername()), objectMapper.writeValueAsBytes(user));
    }

    public Optional<User> loadUser(String username) {
        try {
            Path userFile = getUserFile(username);
            if (Files.exists(userFile)) {
                return Optional.of(objectMapper.readValue(userFile.toFile(), User.class));
            }
        } catch (IOException e) {
            // Log error but return empty
        }
        return Optional.empty();
    }

    public void saveList(String username, CheckList list) throws IOException {
        if (!isValidListId(list.getId())) {
            throw new IllegalArgumentException("Invalid list id");
        }
        AtomicFiles.write(getListFile(username, list.getId()), objectMapper.writeValueAsBytes(list));
    }

    public Optional<CheckList> loadList(String username, String listId) {
        if (!isValidListId(listId)) {
            return Optional.empty();
        }
        try {
            Path listFile = getListFile(username, listId);
            if (Files.exists(listFile)) {
                return Optional.of(objectMapper.readValue(listFile.toFile(), CheckList.class));
            }
        } catch (IOException e) {
            // Log error but return empty
        }
        return Optional.empty();
    }

    public List<CheckList> loadAllLists(String username) {
        List<CheckList> lists = new ArrayList<>();
        Path listsDir = getListsDir(username);

        if (!Files.exists(listsDir)) {
            return lists;
        }

        try (Stream<Path> files = Files.list(listsDir)) {
            files.filter(path -> path.toString().endsWith(".json"))
                 .forEach(path -> {
                     try {
                         CheckList list = objectMapper.readValue(path.toFile(), CheckList.class);
                         lists.add(list);
                     } catch (IOException e) {
                         // Skip invalid files
                     }
                 });
        } catch (IOException e) {
            // Log error but return what we have
        }

        return lists;
    }

    public boolean deleteList(String username, String listId) {
        if (!isValidListId(listId)) {
            return false;
        }
        try {
            Path listFile = getListFile(username, listId);
            return Files.deleteIfExists(listFile);
        } catch (IOException e) {
            return false;
        }
    }
}
