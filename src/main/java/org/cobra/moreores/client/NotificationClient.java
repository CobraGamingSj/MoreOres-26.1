package org.cobra.moreores.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.cobra.moreores.MoreOresModInitializer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

public final class NotificationClient {
    private static final String DEFAULT_API_BASE = "https://moreores-central.vercel.app";
    private static final String API_BASE_PROPERTY = "moreores.notifications.baseUrl";
    private static final long POLL_INTERVAL_NANOS = Duration.ofMinutes(10).toNanos();
    private static final int PAGE_SIZE = 50;
    private static final NotificationClient INSTANCE = new NotificationClient();

    private final HttpClient httpClient;
    private final URI apiBase;
    private final URI notificationsEndpoint;
    private final Path cursorFile;
    private final ArrayDeque<Notification> pendingNotifications = new ArrayDeque<>();
    private final Set<Long> queuedIds = new HashSet<>();

    private long lastProcessedId;
    private long nextPollAtNanos;
    private boolean cursorInitialized;
    private boolean polling;
    private boolean fetchFinished;
    private boolean disabled;

    private NotificationClient() {
        this.cursorFile = FabricLoader.getInstance().getConfigDir().resolve("moreores-notifications.properties");
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        URI base = null;
        URI endpoint = null;
        try {
            String configuredBase = System.getProperty(API_BASE_PROPERTY, DEFAULT_API_BASE).trim();
            while (configuredBase.endsWith("/")) {
                configuredBase = configuredBase.substring(0, configuredBase.length() - 1);
            }
            base = URI.create(configuredBase);
            if (base.getHost() == null || !("https".equalsIgnoreCase(base.getScheme()) || "http".equalsIgnoreCase(base.getScheme()))) {
                throw new IllegalArgumentException("The notification API base URL must be an HTTP or HTTPS origin.");
            }
            if (base.getRawQuery() != null || base.getRawFragment() != null || (base.getRawPath() != null && !base.getRawPath().isEmpty())) {
                throw new IllegalArgumentException("The notification API base URL must not include a path, query, or fragment.");
            }
            endpoint = URI.create(base.toString() + "/api/v1/notifications/");
        } catch (RuntimeException exception) {
            disabled = true;
            MoreOresModInitializer.LOGGER.error("MoreOres+ notifications are disabled because the API base URL is invalid.", exception);
        }
        this.apiBase = base;
        this.notificationsEndpoint = endpoint;
        loadCursor();
    }

    public static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(INSTANCE::onClientTick);
    }

    private void onClientTick(Minecraft client) {
        drainPendingNotifications(client);
        if (disabled || polling || !pendingNotifications.isEmpty() || System.nanoTime() < nextPollAtNanos) {
            return;
        }

        polling = true;
        fetchFinished = false;
        Long cursor = cursorInitialized ? lastProcessedId : null;
        requestPage(client, cursor);
    }

    private void requestPage(Minecraft client, Long afterId) {
        String query = afterId == null ? "" : "?after_id=" + afterId + "&limit=" + PAGE_SIZE;
        URI requestUri = URI.create(notificationsEndpoint.toString() + query);
        HttpRequest request = HttpRequest.newBuilder(requestUri)
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .header("User-Agent", "MoreOres+ Central notifications")
                .GET()
                .build();

        httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .whenComplete((response, error) -> {
                    if (error != null) {
                        client.execute(() -> handleFailure(client, error));
                        return;
                    }
                    if (response.statusCode() != 200) {
                        client.execute(() -> handleFailure(client, new IOException("Notification API returned HTTP " + response.statusCode())));
                        return;
                    }
                    try {
                        Page page = parsePage(response.body());
                        client.execute(() -> handlePage(client, afterId, page));
                    } catch (RuntimeException exception) {
                        client.execute(() -> handleFailure(client, exception));
                    }
                });
    }

    private Page parsePage(String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonArray values = root.getAsJsonArray("items");
        long nextCursor = root.get("next_cursor").getAsLong();
        boolean hasMore = root.get("has_more").getAsBoolean();
        List<Notification> notifications = new ArrayList<>(values.size());

        for (JsonElement value : values) {
            JsonObject item = value.getAsJsonObject();
            notifications.add(new Notification(
                    item.get("id").getAsLong(),
                    item.get("type").getAsString(),
                    item.get("title").getAsString(),
                    item.get("summary").getAsString(),
                    item.get("priority").getAsString(),
                    item.get("url").getAsString()
            ));
        }
        return new Page(notifications, nextCursor, hasMore);
    }

    private void handlePage(Minecraft client, Long requestedAfterId, Page page) {
        if (requestedAfterId == null && page.notifications().isEmpty() && !cursorInitialized) {
            lastProcessedId = Math.max(0, page.nextCursor());
            cursorInitialized = true;
            saveCursor();
        }

        for (Notification notification : page.notifications()) {
            if (notification.id() > lastProcessedId && queuedIds.add(notification.id())) {
                pendingNotifications.addLast(notification);
            }
        }
        drainPendingNotifications(client);

        if (page.hasMore()) {
            long priorCursor = requestedAfterId == null ? -1 : requestedAfterId;
            if (page.nextCursor() <= priorCursor) {
                handleFailure(client, new IOException("Notification API returned a non-advancing cursor."));
                return;
            }
            requestPage(client, page.nextCursor());
            return;
        }

        fetchFinished = true;
        nextPollAtNanos = System.nanoTime() + POLL_INTERVAL_NANOS;
        if (pendingNotifications.isEmpty()) {
            polling = false;
        }
    }

    private void drainPendingNotifications(Minecraft client) {
        if (client.player == null) {
            return;
        }

        while (!pendingNotifications.isEmpty()) {
            Notification notification = pendingNotifications.peekFirst();
            if (notification.id() > lastProcessedId) {
                client.gui.hud.getChat().addClientSystemMessage(toChatMessage(notification));
                lastProcessedId = notification.id();
                cursorInitialized = true;
                saveCursor();
            }
            pendingNotifications.removeFirst();
            queuedIds.remove(notification.id());
        }

        if (fetchFinished) {
            polling = false;
        }
    }

    private Component toChatMessage(Notification notification) {
        URI url = trustedNotificationUrl(notification.url());
        ChatFormatting color = priorityColor(notification.priority());
        MutableComponent prefix = Component.literal("[MoreOres+ Central] ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
        Component kind;
        String action;

        if ("poll".equals(notification.type())) {
            kind = Component.literal("New poll: ").withStyle(ChatFormatting.LIGHT_PURPLE);
            action = "[Vote]";
        } else {
            String priorityLabel = switch (notification.priority()) {
                case "critical" -> "[CRITICAL] ";
                case "important" -> "[IMPORTANT] ";
                default -> "[Announcement] ";
            };
            kind = Component.literal(priorityLabel).withStyle(color, ChatFormatting.BOLD);
            action = "[Read]";
        }

        Component title = linkedText(notification.title(), url, color);
        MutableComponent message = prefix.append(kind).append(title);
        if (!notification.summary().isBlank()) {
            message = message.append(Component.literal(" — " + notification.summary()).withStyle(ChatFormatting.GRAY));
        }
        return message.append(Component.literal(" ")).append(linkedText(action, url, ChatFormatting.AQUA));
    }

    private MutableComponent linkedText(String text, URI url, ChatFormatting color) {
        MutableComponent component = Component.literal(text).withStyle(style -> style.withColor(color).withUnderlined(url != null));
        return url == null ? component : component.withStyle(style -> style.withClickEvent(new ClickEvent.OpenUrl(url)));
    }

    private URI trustedNotificationUrl(String value) {
        try {
            URI uri = URI.create(value);
            if (uri.getHost() == null
                    || !uri.getHost().equalsIgnoreCase(apiBase.getHost())
                    || !uri.getScheme().equalsIgnoreCase(apiBase.getScheme())
                    || uri.getPort() != apiBase.getPort()) {
                MoreOresModInitializer.LOGGER.warn("Ignoring notification link outside the configured MoreOres+ Central host.");
                return null;
            }
            return uri;
        } catch (RuntimeException exception) {
            MoreOresModInitializer.LOGGER.warn("Ignoring an invalid notification link.", exception);
            return null;
        }
    }

    private ChatFormatting priorityColor(String priority) {
        return switch (priority) {
            case "critical" -> ChatFormatting.RED;
            case "important" -> ChatFormatting.YELLOW;
            default -> ChatFormatting.GRAY;
        };
    }

    private void handleFailure(Minecraft client, Throwable error) {
        MoreOresModInitializer.LOGGER.warn("Could not retrieve MoreOres+ Central notifications; will retry later.", error);
        fetchFinished = true;
        nextPollAtNanos = System.nanoTime() + POLL_INTERVAL_NANOS;
        drainPendingNotifications(client);
        if (pendingNotifications.isEmpty()) {
            polling = false;
        }
    }

    private void loadCursor() {
        if (!Files.exists(cursorFile)) {
            return;
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(cursorFile)) {
            properties.load(input);
            if (Boolean.parseBoolean(properties.getProperty("initialized", "false"))) {
                lastProcessedId = Math.max(0, Long.parseLong(properties.getProperty("lastProcessedId", "0")));
                cursorInitialized = true;
            }
        } catch (IOException | RuntimeException exception) {
            MoreOresModInitializer.LOGGER.warn("Could not read the MoreOres+ notification cursor; starting a fresh cursor.", exception);
            lastProcessedId = 0;
            cursorInitialized = false;
        }
    }

    private void saveCursor() {
        Properties properties = new Properties();
        properties.setProperty("initialized", Boolean.toString(cursorInitialized));
        properties.setProperty("lastProcessedId", Long.toString(lastProcessedId));
        Path temporaryFile = null;
        try {
            Files.createDirectories(cursorFile.getParent());
            temporaryFile = Files.createTempFile(cursorFile.getParent(), "moreores-notifications-", ".tmp");
            try (OutputStream output = Files.newOutputStream(temporaryFile)) {
                properties.store(output, "MoreOres+ Central notification cursor");
            }
            try {
                Files.move(temporaryFile, cursorFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, cursorFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            MoreOresModInitializer.LOGGER.warn("Could not save the MoreOres+ notification cursor.", exception);
        } finally {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException exception) {
                    MoreOresModInitializer.LOGGER.debug("Could not remove a temporary notification cursor file.", exception);
                }
            }
        }
    }

    private record Notification(long id, String type, String title, String summary, String priority, String url) {
    }

    private record Page(List<Notification> notifications, long nextCursor, boolean hasMore) {
    }
}
