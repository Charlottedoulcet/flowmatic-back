package com.flowmatic.flowmatic_back;

import java.util.List;

import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;

/** Captures logback events of one class; call close() when done. */
public class LogCapture implements AutoCloseable {

  private final Logger logger;
  private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

  public LogCapture(Class<?> source) {
    logger = (Logger) LoggerFactory.getLogger(source);
    appender.start();
    logger.addAppender(appender);
  }

  public List<ILoggingEvent> events() {
    return appender.list;
  }

  public List<ILoggingEvent> at(Level level) {
    return appender.list.stream().filter(e -> e.getLevel() == level).toList();
  }

  /** Formatted message plus any throwable class/message, i.e. everything that would reach the log file. */
  public static String text(ILoggingEvent e) {
    StringBuilder sb = new StringBuilder(e.getFormattedMessage());
    for (IThrowableProxy t = e.getThrowableProxy(); t != null; t = t.getCause()) {
      sb.append(' ').append(t.getClassName()).append(' ').append(t.getMessage());
    }
    return sb.toString();
  }

  public String allText() {
    return appender.list.stream().map(LogCapture::text).reduce("", (a, b) -> a + "\n" + b);
  }

  @Override
  public void close() {
    logger.detachAppender(appender);
  }
}
