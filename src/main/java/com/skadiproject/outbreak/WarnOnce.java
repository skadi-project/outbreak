package com.skadiproject.outbreak;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * S24.4: одно предупреждение в лог на идентификатор, без спама.
 *
 * <p>Мусорные данные (битый компонент яйца, неизвестный вид) могут
 * встречаться в стеках многократно — например, цвет считается на клиенте
 * каждый кадр рендера, призыв яйцом повторяется каждый клик. Логирующий
 * код спрашивает {@link #first} и пишет предупреждение только для первого
 * появления идентификатора.
 *
 * <p>Набор ключей ограничен ({@value #MAX_IDS}): поток мусорных
 * идентификаторов не должен расти бесконечно; после лимита новые
 * предупреждения прекращаются.
 */
public final class WarnOnce {

    /** Лимит числа идентификаторов с предупреждениями. */
    private static final int MAX_IDS = 256;

    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();

    private WarnOnce() {
    }

    /**
     * true, если для ключа предупреждение ещё не писали — вызывающий код
     * логирует сам. Ключ составляется из категории и идентификатора
     * (например {@code "egg-variant-unknown:" + id}).
     */
    public static boolean first(String key) {
        if (SEEN.size() >= MAX_IDS) {
            return false;
        }
        return SEEN.add(key);
    }

    /** Ключ уже использован (проверка в тестах). */
    public static boolean seen(String key) {
        return SEEN.contains(key);
    }
}
