package com.extendedclip.deluxemenus.utils;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Color;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class StringUtils {

    private static final char SECTION_CHAR = '§';
    private static final String COLOR_CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx";

    private static final String NORMAL = "abcdefghijklmnopqrstuvwxyz";
    private static final String SMALL = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";

    private static final Pattern HEX_PATTERN = Pattern
            .compile("&(#[a-f0-9]{6})", Pattern.CASE_INSENSITIVE);
    private static final Pattern MINI_MESSAGE_TAG_PATTERN = Pattern.compile("<[/!]?[a-zA-Z#][^<>]*>");
    private static final Pattern IGNORED_TAG_PATTERN = Pattern.compile("</?ignored>", Pattern.CASE_INSENSITIVE);

    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character(SECTION_CHAR)
            .hexCharacter('#')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    public static final MiniMessage MM = MiniMessage.builder()
            .tags(TagResolver.builder()
                    .resolver(StandardTags.defaults())
                    .resolver(getSmallCapResolver())
                    .build())
            .build();

    public static TagResolver getSmallCapResolver() {
        return TagResolver.resolver("small", (args, ctx) -> {
            if (!args.hasNext()) {
                throw new IllegalArgumentException("Small tag requires an argument");
            }
            final String input = args.pop().value();
            return Tag.inserting(Component.text(toSmallCap(input)));
        });
    }

    public static String toSmallCap(final String text) {
        final StringBuilder out = new StringBuilder();

        for (final char c : text.toCharArray()) {
            final int index = NORMAL.indexOf(Character.toLowerCase(c));
            if (index != -1) {
                out.append(SMALL.charAt(index));
            } else {
                out.append(c);
            }
        }

        return out.toString();
    }

    /**
     * Translates the ampersand color codes like '&7' to their section symbol counterparts like '§7'.
     * <br>
     * It also translates hex colors like '&#aaFF00' to their section symbol counterparts like '§x§a§a§F§F§0§0'.
     *
     * @param input The string in which to translate the color codes.
     * @return The string with the translated colors.
     */
    @NotNull
    public static String legacyColor(@NotNull String input) {
        final Matcher matcher = HEX_PATTERN.matcher(input);
        final StringBuilder builder = new StringBuilder();

        while (matcher.find()) {
            final StringBuilder replacement = new StringBuilder().append(SECTION_CHAR).append('x');
            for (final char character : matcher.group(1).substring(1).toCharArray()) {
                replacement.append(SECTION_CHAR).append(character);
            }
            matcher.appendReplacement(builder, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(builder);

        final char[] characters = builder.toString().toCharArray();
        for (int i = 0; i < characters.length - 1; i++) {
            if (characters[i] != '&' || COLOR_CODES.indexOf(characters[i + 1]) == -1) continue;
            characters[i] = SECTION_CHAR;
            characters[i + 1] = Character.toLowerCase(characters[i + 1]);
        }

        return new String(characters);
    }

    /**
     * Parses a configured string into a component. MiniMessage tags (including {@code <small:...>}),
     * legacy formatting and section symbols are supported. Legacy codes may also be used in a
     * MiniMessage string.
     */
    @NotNull
    public static Component color(@NotNull String input) {
        // Placeholder trả về <ignored> => ẩn đi (xóa tag); có giá trị khác thì vẫn hiển thị bình thường.
        if (containsIgnored(input)) {
            input = IGNORED_TAG_PATTERN.matcher(input).replaceAll("");
            if (input.isBlank()) {
                return Component.empty();
            }
        }

        if (containsMiniMessageTags(input)) {
            try {
                return MM.deserialize(legacyCodesToMiniMessage(input))
                        .applyFallbackStyle(TextDecoration.ITALIC.withState(false));
            } catch (final RuntimeException ignored) {
                // Malformed MiniMessage should not prevent a menu or message from being displayed.
            }
        }
        return SERIALIZER.deserialize(legacyColor(input));
    }

    /**
     * Parses item display name / lore text.
     *
     * @param suppressDefaultItalics when {@code true}, italics are turned off for any part of the
     *                               text that does not set them, so item text is non-italic unless
     *                               the author writes {@code &o}. When {@code false} italics are
     *                               left untouched and the server's default applies. On 1.20.6
     *                               that renders unformatted text italic. See
     *                               {@code GeneralConfig#suppressDefaultItalics}.
     */
    @NotNull
    public static Component colorItemText(@NotNull final String input, final boolean suppressDefaultItalics) {
        final Component component = color(input);
        if (containsMiniMessageTags(input)) {
            return component.applyFallbackStyle(TextDecoration.ITALIC.withState(false));
        }
        return suppressDefaultItalics
                ? component.applyFallbackStyle(TextDecoration.ITALIC.withState(false))
                : component;
    }

    @NotNull
    public static Component colorize(@NotNull final String text) {
        return colorItemText(text, true);
    }

    @NotNull
    public static List<Component> colorize(@NotNull final List<String> textList) {
        return textList.stream().map(StringUtils::colorize).toList();
    }


    public static boolean isIgnored(@NotNull final String input) {
        return containsIgnored(input)
                && IGNORED_TAG_PATTERN.matcher(input).replaceAll("").isBlank();
    }

    public static boolean containsIgnored(@NotNull final String input) {
        return IGNORED_TAG_PATTERN.matcher(input).find();
    }

    private static boolean containsMiniMessageTags(@NotNull final String input) {
        return MINI_MESSAGE_TAG_PATTERN.matcher(input).find();
    }

    /**
     * Converts legacy codes to MiniMessage tags so both formats can be combined in one string.
     * The input is first passed through {@link #legacyColor(String)} to handle ampersand codes and
     * the &#RRGGBB syntax.
     */
    @NotNull
    private static String legacyCodesToMiniMessage(@NotNull final String input) {
        final String legacy = legacyColor(input);
        final StringBuilder result = new StringBuilder(legacy.length());

        for (int index = 0; index < legacy.length(); index++) {
            final char current = legacy.charAt(index);
            if (current != SECTION_CHAR || index + 1 >= legacy.length()) {
                result.append(current);
                continue;
            }

            if (legacy.charAt(index + 1) == 'x' && hasLegacyHexAt(legacy, index)) {
                result.append("<#");
                for (int digit = 0; digit < 6; digit++) {
                    result.append(legacy.charAt(index + 3 + digit * 2));
                }
                result.append('>');
                index += 13;
                continue;
            }

            final String tag = legacyTag(legacy.charAt(index + 1));
            if (tag == null) {
                result.append(current);
                continue;
            }

            result.append('<').append(tag).append('>');
            index++;
        }

        return result.toString();
    }

    private static boolean hasLegacyHexAt(@NotNull final String input, final int index) {
        if (index + 13 >= input.length()) return false;
        for (int digit = 0; digit < 6; digit++) {
            final int sectionIndex = index + 2 + digit * 2;
            if (input.charAt(sectionIndex) != SECTION_CHAR
                    || Character.digit(input.charAt(sectionIndex + 1), 16) == -1) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    private static String legacyTag(final char code) {
        return switch (Character.toLowerCase(code)) {
            case '0' -> "black";
            case '1' -> "dark_blue";
            case '2' -> "dark_green";
            case '3' -> "dark_aqua";
            case '4' -> "dark_red";
            case '5' -> "dark_purple";
            case '6' -> "gold";
            case '7' -> "gray";
            case '8' -> "dark_gray";
            case '9' -> "blue";
            case 'a' -> "green";
            case 'b' -> "aqua";
            case 'c' -> "red";
            case 'd' -> "light_purple";
            case 'e' -> "yellow";
            case 'f' -> "white";
            case 'k' -> "obfuscated";
            case 'l' -> "bold";
            case 'm' -> "strikethrough";
            case 'n' -> "underlined";
            case 'o' -> "italic";
            case 'r' -> "reset";
            default -> null;
        };
    }

    @NotNull
    public static String legacy(@Nullable final Component component) {
        return component == null ? "" : SERIALIZER.serialize(component);
    }


    @NotNull
    public static String replacePlaceholdersAndArguments(@NotNull String input, final @Nullable Map<String, String> arguments,
                                                         final @Nullable Player player,
                                                         final boolean parsePlaceholdersInsideArguments,
                                                         final boolean parsePlaceholdersAfterArguments) {
        if (player == null) {
            return replaceArguments(input, arguments, null, parsePlaceholdersInsideArguments);
        }

        if (parsePlaceholdersAfterArguments) {
            return replacePlaceholders(replaceArguments(input, arguments, player, parsePlaceholdersInsideArguments), player);
        }

        return replaceArguments(replacePlaceholders(input, player), arguments, player, parsePlaceholdersInsideArguments);
    }

    @NotNull
    public static String replacePlaceholders(final @NotNull String input, final @NotNull Player player) {
        return PlaceholderAPI.setPlaceholders(player, input);
    }

    @NotNull
    public static String replaceArguments(@NotNull String input, final @Nullable Map<String, String> arguments,
                                          final @Nullable Player player, boolean parsePlaceholdersInsideArguments) {
        if (arguments == null || arguments.isEmpty()) {
            return input;
        }

        for (final Map.Entry<String, String> entry : arguments.entrySet()) {
            final String value = player != null && parsePlaceholdersInsideArguments
                    ? replacePlaceholders(entry.getValue(), player)
                    : entry.getValue();
            input = input.replace("{" + entry.getKey() + "}", value);
        }

        return input;
    }

    @Nullable
    public static Color parseRGBColor(@NotNull final String input) {
        final String[] parts = input.split(",");
        try {
            return Color.fromRGB(
                    Integer.parseInt(parts[0].trim()),
                    Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim())
            );
        } catch (final Exception exception) {
            return null;
        }
    }
}