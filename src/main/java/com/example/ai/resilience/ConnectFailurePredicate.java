package com.example.ai.resilience;

import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.util.function.Predicate;

public class ConnectFailurePredicate
        implements Predicate<Throwable> {

    @Override
    public boolean test(Throwable exception) {

        Throwable current = exception;

        while (current != null) {

            if (current instanceof ConnectException
                    || current instanceof HttpConnectTimeoutException) {

                return true;
            }

            current = current.getCause();
        }

        return false;
    }
}