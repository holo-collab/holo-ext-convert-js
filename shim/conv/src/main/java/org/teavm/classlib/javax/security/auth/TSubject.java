package org.teavm.classlib.javax.security.auth;

import java.security.PrivilegedActionException;
import java.security.PrivilegedExceptionAction;

/** Minimal javax.security.auth.Subject stand-in executing PrivilegedExceptionAction directly. */
public final class TSubject {
    public TSubject() {}

    public static <T> T doAs(javax.security.auth.Subject subject, PrivilegedExceptionAction<T> action)
            throws PrivilegedActionException {
        if (action == null) throw new NullPointerException("action");
        try {
            return action.run();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new PrivilegedActionException(e);
        }
    }
}
