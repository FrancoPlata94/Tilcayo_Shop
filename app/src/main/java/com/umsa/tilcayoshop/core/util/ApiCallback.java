package com.umsa.tilcayoshop.core.util;

/** Callback asincrono simple para las operaciones de red. */
public interface ApiCallback<T> {
    void onSuccess(T result);

    void onError(String error);
}
