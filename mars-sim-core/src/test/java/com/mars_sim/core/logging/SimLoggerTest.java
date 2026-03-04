package com.mars_sim.core.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SimLoggerTest {

	private final List<HandlerRef> attachedHandlers = new ArrayList<>();

	@Test
	void getLoggerCachesByName() {
		String loggerName = "com.mars_sim.core.logging.SimLoggerTest.Cache." + UUID.randomUUID();
		SimLogger first = SimLogger.getLogger(loggerName);
		SimLogger second = SimLogger.getLogger(loggerName);

		assertSame(first, second);
	}

	@Test
	void throttledSystemLogsSuppressImmediateRepeat() {
		String loggerName = "com.mars_sim.core.logging.SimLoggerTest.Throttle." + UUID.randomUUID();
		SimLogger logger = SimLogger.getLogger(loggerName);
		CaptureHandler capture = attachCapture(loggerName);

		emitRepeatedSystemInfo(logger, 10_000L, 3);

		assertEquals(1, capture.records().size());
		assertTrue(capture.lastMessage().contains("[System] throttle-check"));
	}

	@Test
	void systemLogsTrimDuplicateSourcePrefixAtStart() {
		String loggerName = "com.mars_sim.core.logging.SimLoggerTest.Prefix." + UUID.randomUUID();
		SimLogger logger = SimLogger.getLogger(loggerName);
		CaptureHandler capture = attachCapture(loggerName);

		String sourcePrefix = logger.getSourceName() + " : ";
		logger.info(10_000L, sourcePrefix + "message");

		assertEquals(1, capture.records().size());
		String message = capture.lastMessage();
		assertTrue(message.contains(logger.getSourceName() + " : [System] message"));
		assertFalse(message.contains(logger.getSourceName() + " : [System] " + sourcePrefix));
	}

	@AfterEach
	void cleanupHandlers() {
		for (HandlerRef ref : attachedHandlers) {
			ref.logger().removeHandler(ref.handler());
			ref.handler().close();
		}
		attachedHandlers.clear();
	}

	private CaptureHandler attachCapture(String loggerName) {
		Logger root = Logger.getLogger(loggerName);
		root.setUseParentHandlers(false);
		root.setLevel(Level.ALL);

		CaptureHandler capture = new CaptureHandler();
		capture.setLevel(Level.ALL);
		root.addHandler(capture);

		attachedHandlers.add(new HandlerRef(root, capture));
		return capture;
	}

	private static void emitRepeatedSystemInfo(SimLogger logger, long timeBetweenLogs, int repeats) {
		for (int i = 0; i < repeats; i++) logger.info(timeBetweenLogs, "throttle-check");
	}

	private record HandlerRef(Logger logger, Handler handler) {}

	private static class CaptureHandler extends Handler {
		private final List<LogRecord> records = new ArrayList<>();

		@Override
		public void publish(LogRecord record) {
			records.add(record);
		}

		@Override
		public void flush() {
			// No-op
		}

		@Override
		public void close() {
			records.clear();
		}

		List<LogRecord> records() {
			return records;
		}

		String lastMessage() {
			return records.get(records.size() - 1).getMessage();
		}
	}
}
