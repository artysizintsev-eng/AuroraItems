
package ru.aurora.items;

import ru.aurora.items.Messages;

final class UserMessageException
extends IllegalArgumentException {
    final Messages.Request request;

    UserMessageException(String key, Object ... arguments) {
        super(key);
        this.request = new Messages.Request(key, arguments);
    }
}

