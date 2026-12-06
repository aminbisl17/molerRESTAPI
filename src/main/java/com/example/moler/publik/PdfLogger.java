package com.example.moler.publik;

import com.openhtmltopdf.util.Diagnostic;
import com.openhtmltopdf.util.XRLog;
import com.openhtmltopdf.util.XRLogger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.logging.Level;

/**
 * Sends OpenHTMLtoPDF's logging (java.util.logging on stderr by default, which
 * Azure shows as "Error") to SLF4J with the right levels. Logger names are
 * com.openhtmltopdf.*; application.properties keeps them at WARN.
 */
public final class PdfLogger implements XRLogger {

    private static volatile boolean instaluar;

    /** Installs this logger once (call before rendering). */
    public static void instalo() {
        if (!instaluar) {
            synchronized (PdfLogger.class) {
                if (!instaluar) {
                    XRLog.setLoggerImpl(new PdfLogger());
                    instaluar = true;
                }
            }
        }
    }

    private static Logger logger(String where) {
        return LoggerFactory.getLogger(where == null ? "com.openhtmltopdf" : where);
    }

    @Override
    public void log(String where, Level level, String msg) {
        log(where, level, msg, null);
    }

    @Override
    public void log(String where, Level level, String msg, Throwable th) {
        Logger l = logger(where);
        int v = level == null ? Level.INFO.intValue() : level.intValue();

        if (v >= Level.SEVERE.intValue()) {
            l.error(msg, th);
        } else if (v >= Level.WARNING.intValue()) {
            l.warn(msg, th);
        } else if (v >= Level.INFO.intValue()) {
            l.info(msg, th);
        } else if (v >= Level.FINE.intValue()) {
            l.debug(msg, th);
        } else {
            l.trace(msg, th);
        }
    }

    @Override
    public void setLevel(String logger, Level level) {
        // levels come from the Spring logging config (logging.level.com.openhtmltopdf)
    }

    @Override
    public boolean isLogLevelEnabled(Diagnostic diagnostic) {
        Logger l = logger(diagnostic.getLogMessageId() == null ? null : diagnostic.getLogMessageId().getWhere());
        int v = diagnostic.getLevel() == null ? Level.INFO.intValue() : diagnostic.getLevel().intValue();

        if (v >= Level.SEVERE.intValue()) return l.isErrorEnabled();
        if (v >= Level.WARNING.intValue()) return l.isWarnEnabled();
        if (v >= Level.INFO.intValue()) return l.isInfoEnabled();
        if (v >= Level.FINE.intValue()) return l.isDebugEnabled();
        return l.isTraceEnabled();
    }
}
