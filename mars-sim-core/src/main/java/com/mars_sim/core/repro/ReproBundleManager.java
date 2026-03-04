/*
 * Mars Simulation Project
 * ReproBundleManager.java
 * @date 2026-02-27
 */

package com.mars_sim.core.repro;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Consumer;

import com.mars_sim.core.SimulationBuilder;
import com.mars_sim.core.SimulationRuntime;
import com.mars_sim.core.replay.SimulationReplayManager;
import com.mars_sim.core.tool.RandomUtil;

/**
 * Builds reproducibility bundles containing deterministic replay configuration,
 * startup metadata and helper commands for bug reports.
 */
public final class ReproBundleManager {

	public static final String REPRO_BUNDLE_ARG = "repro-bundle";
	public static final String REPRO_SEED_ARG = "repro-seed";
	public static final long DEFAULT_REPRO_SEED = 640_111L;
	public static final Path DEFAULT_BUNDLE_ROOT = Path.of("target", "repro-bundles");

	private static final String PROP_MODE = "marssim.replay.mode";
	private static final String PROP_FILE = "marssim.replay.file";
	private static final String PROP_SEED = "marssim.replay.seed";
	private static final String PROP_STRICT = "marssim.replay.strict";
	private static final DateTimeFormatter UTC_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
			.withZone(ZoneOffset.UTC);

	private ReproBundleManager() {
	}

	/**
	 * Creates a new repro bundle directory and enables deterministic replay recording
	 * for the current process.
	 *
	 * @param entrypointName  user-facing entrypoint label (for example: "ui")
	 * @param mainClassName   entrypoint main class name
	 * @param rawArgs         original CLI args
	 * @param builder         parsed simulation builder
	 * @param bundleRoot      target root directory (defaults to {@link #DEFAULT_BUNDLE_ROOT})
	 * @param replaySeed      deterministic seed used for replay recording
	 * @return active session handle for status/error logging
	 * @throws IOException if bundle files cannot be created
	 */
	public static BundleSession createAndActivate(String entrypointName, String mainClassName,
			String[] rawArgs, SimulationBuilder builder, Path bundleRoot, long replaySeed) throws IOException {

		Objects.requireNonNull(entrypointName, "entrypointName");
		Objects.requireNonNull(mainClassName, "mainClassName");
		Objects.requireNonNull(rawArgs, "rawArgs");
		Objects.requireNonNull(builder, "builder");
		if (replaySeed < 0L) {
			throw new IllegalArgumentException("Replay seed must be non-negative.");
		}

		Path root = (bundleRoot == null ? DEFAULT_BUNDLE_ROOT : bundleRoot).toAbsolutePath();
		Files.createDirectories(root);

		String runId = sanitize(entrypointName) + "-" + UTC_STAMP.format(Instant.now()) + "-seed-" + replaySeed;
		Path bundleDir = createUniqueDirectory(root, runId);
		Path replayFile = bundleDir.resolve("session.replay");
		Path statusFile = bundleDir.resolve("status.log");
		Path metadataFile = bundleDir.resolve("metadata.properties");
		Path commandFile = bundleDir.resolve("replay-command.txt");
		Path shellScript = bundleDir.resolve("replay.sh");
		Path cmdScript = bundleDir.resolve("replay.cmd");
		Path readmeFile = bundleDir.resolve("README.txt");

		List<String> filteredArgs = removeReproArgs(rawArgs);
		LaunchSpec launchSpec = detectLaunchSpec(mainClassName);

		enableReplayRecording(replaySeed, replayFile);

		writeMetadata(metadataFile, entrypointName, rawArgs, filteredArgs, builder, replaySeed, replayFile, launchSpec);
		writeReplayCommand(commandFile, launchSpec, filteredArgs, replaySeed, replayFile);
		writeReplayShellScript(shellScript, launchSpec, filteredArgs, replaySeed);
		writeReplayCmdScript(cmdScript, launchSpec, filteredArgs, replaySeed);
		writeReadme(readmeFile, replayFile.getFileName().toString());

		BundleSession session = new BundleSession(bundleDir, replayFile, statusFile, replaySeed);
		session.appendStatus("Repro bundle initialized.");
		session.appendStatus("Bundle directory: " + bundleDir);
		session.appendStatus("Replay seed: " + replaySeed);
		session.appendStatus("Replay file: " + replayFile.getFileName());
		return session;
	}

	private static void enableReplayRecording(long seed, Path replayFile) throws IOException {
		Files.createDirectories(replayFile.toAbsolutePath().getParent());
		Files.deleteIfExists(replayFile);

		System.setProperty(PROP_MODE, "record");
		System.setProperty(PROP_FILE, replayFile.toAbsolutePath().toString());
		System.setProperty(PROP_SEED, Long.toString(seed));
		System.setProperty(PROP_STRICT, "true");
		SimulationReplayManager.instance().reloadFromSystemProperties();
		RandomUtil.reloadFromReplayConfig();
	}

	private static void writeMetadata(Path metadataFile, String entrypointName, String[] rawArgs,
			List<String> filteredArgs, SimulationBuilder builder, long replaySeed, Path replayFile,
			LaunchSpec launchSpec) throws IOException {

		Properties p = new Properties();
		p.setProperty("bundle.version", "1");
		p.setProperty("created.utc", Instant.now().toString());
		p.setProperty("entrypoint", entrypointName);
		p.setProperty("runtime.shortTitle", safe(SimulationRuntime.SHORT_TITLE));
		p.setProperty("runtime.dataDir", safe(SimulationRuntime.getDataDir()));
		p.setProperty("runtime.saveDir", safe(SimulationRuntime.getSaveDir()));
		p.setProperty("java.version", safe(System.getProperty("java.version")));
		p.setProperty("java.vendor", safe(System.getProperty("java.vendor")));
		p.setProperty("os.name", safe(System.getProperty("os.name")));
		p.setProperty("os.arch", safe(System.getProperty("os.arch")));

		p.setProperty("replay.mode", "record");
		p.setProperty("replay.seed", Long.toString(replaySeed));
		p.setProperty("replay.file", replayFile.getFileName().toString());
		p.setProperty("replay.strict", "true");

		p.setProperty("builder.scenario", safe(builder.getScenarioName()));
		p.setProperty("builder.template", safe(builder.getTemplate()));
		p.setProperty("builder.sponsor", safe(builder.getAuthorityName()));
		p.setProperty("builder.location", (builder.getLocation() == null ? "" : builder.getLocation().toString()));
		p.setProperty("builder.simFile", (builder.getSimFile() == null ? "" : builder.getSimFile().getAbsolutePath()));

		p.setProperty("launcher.type", launchSpec.kind().name().toLowerCase(Locale.ENGLISH));
		p.setProperty("launcher.value", launchSpec.launcher());
		p.setProperty("launcher.classpath", safe(launchSpec.classpath()));

		p.setProperty("cli.raw.count", Integer.toString(rawArgs.length));
		for (int i = 0; i < rawArgs.length; i++) {
			p.setProperty("cli.raw." + i, rawArgs[i]);
		}
		p.setProperty("cli.filtered.count", Integer.toString(filteredArgs.size()));
		for (int i = 0; i < filteredArgs.size(); i++) {
			p.setProperty("cli.filtered." + i, filteredArgs.get(i));
		}

		try (var out = Files.newOutputStream(metadataFile, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
			p.store(out, "Mars Simulation reproducibility bundle metadata");
		}
	}

	private static void writeReplayCommand(Path commandFile, LaunchSpec launchSpec, List<String> filteredArgs,
			long replaySeed, Path replayFile) throws IOException {
		List<String> launchTokens = new ArrayList<>();
		launchTokens.add("java");
		launchTokens.add("-D" + PROP_MODE + "=replay");
		launchTokens.add("-D" + PROP_FILE + "=" + replayFile.toAbsolutePath());
		launchTokens.add("-D" + PROP_SEED + "=" + replaySeed);
		launchTokens.add("-D" + PROP_STRICT + "=true");
		launchTokens.addAll(launchSpec.toTokens());
		launchTokens.addAll(filteredArgs);

		String shellCommand = joinShellTokens(launchTokens);
		String cmdCommand = joinCmdTokens(launchTokens);

		String content = "# POSIX shell\n" + shellCommand + System.lineSeparator()
				+ System.lineSeparator()
				+ "# Windows cmd.exe" + System.lineSeparator()
				+ cmdCommand + System.lineSeparator();

		Files.writeString(commandFile, content, StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
	}

	private static void writeReplayShellScript(Path scriptPath, LaunchSpec launchSpec, List<String> filteredArgs,
			long replaySeed) throws IOException {
		List<String> launchTokens = new ArrayList<>(launchSpec.toTokens());
		launchTokens.addAll(filteredArgs);
		String launchSegment = joinShellTokens(launchTokens);

		String script = "#!/usr/bin/env bash\n"
				+ "set -euo pipefail\n"
				+ "BUNDLE_DIR=\"$(cd \"$(dirname \"${BASH_SOURCE[0]}\")\" && pwd)\"\n"
				+ "java -D" + PROP_MODE + "=replay "
				+ "\"-D" + PROP_FILE + "=${BUNDLE_DIR}/session.replay\" "
				+ "-D" + PROP_SEED + "=" + replaySeed + " "
				+ "-D" + PROP_STRICT + "=true "
				+ launchSegment + "\n";

		Files.writeString(scriptPath, script, StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
	}

	private static void writeReplayCmdScript(Path scriptPath, LaunchSpec launchSpec, List<String> filteredArgs,
			long replaySeed) throws IOException {
		List<String> launchTokens = new ArrayList<>(launchSpec.toTokens());
		launchTokens.addAll(filteredArgs);
		String launchSegment = joinCmdTokens(launchTokens);

		String script = "@echo off\r\n"
				+ "setlocal\r\n"
				+ "set \"BUNDLE_DIR=%~dp0\"\r\n"
				+ "java -D" + PROP_MODE + "=replay "
				+ "\"-D" + PROP_FILE + "=%BUNDLE_DIR%session.replay\" "
				+ "-D" + PROP_SEED + "=" + replaySeed + " "
				+ "-D" + PROP_STRICT + "=true "
				+ launchSegment + "\r\n";

		Files.writeString(scriptPath, script, StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
	}

	private static void writeReadme(Path readmeFile, String replayFileName) throws IOException {
		String readme = "Reproduction Bundle\n"
				+ "===================\n"
				+ "Files:\n"
				+ "- metadata.properties : scenario/template/CLI/runtime metadata\n"
				+ "- status.log          : minimal startup/status logging\n"
				+ "- " + replayFileName + " : deterministic replay recording\n"
				+ "- replay-command.txt  : copy/paste replay commands\n"
				+ "- replay.sh / replay.cmd : one-step replay helpers\n";

		Files.writeString(readmeFile, readme, StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
	}

	private static LaunchSpec detectLaunchSpec(String mainClassName) {
		String sunCommand = safe(System.getProperty("sun.java.command"));
		List<String> parsed = splitCommandLine(sunCommand);
		if (!parsed.isEmpty()) {
			String launcher = parsed.get(0);
			if (launcher.toLowerCase(Locale.ENGLISH).endsWith(".jar")) {
				return new LaunchSpec(LaunchKind.JAR, launcher, "");
			}
			return new LaunchSpec(LaunchKind.CLASS, launcher, safe(System.getProperty("java.class.path")));
		}
		return new LaunchSpec(LaunchKind.CLASS, mainClassName, safe(System.getProperty("java.class.path")));
	}

	private static List<String> splitCommandLine(String command) {
		List<String> tokens = new ArrayList<>();
		if ((command == null) || command.isBlank()) {
			return tokens;
		}

		StringBuilder current = new StringBuilder();
		boolean inQuotes = false;
		char quoteChar = '"';
		for (int i = 0; i < command.length(); i++) {
			char c = command.charAt(i);
			if (inQuotes) {
				if (c == quoteChar) {
					inQuotes = false;
				}
				else if ((c == '\\') && (i + 1 < command.length()) && (command.charAt(i + 1) == quoteChar)) {
					current.append(quoteChar);
					i++;
				}
				else {
					current.append(c);
				}
			}
			else if ((c == '"') || (c == '\'')) {
				inQuotes = true;
				quoteChar = c;
			}
			else if (Character.isWhitespace(c)) {
				if (current.length() > 0) {
					tokens.add(current.toString());
					current.setLength(0);
				}
			}
			else {
				current.append(c);
			}
		}
		if (current.length() > 0) {
			tokens.add(current.toString());
		}
		return tokens;
	}

	private static List<String> removeReproArgs(String[] rawArgs) {
		List<String> filtered = new ArrayList<>();
		for (int i = 0; i < rawArgs.length; i++) {
			String arg = rawArgs[i];
			if (matchesOption(arg, REPRO_BUNDLE_ARG)) {
				if ((i + 1) < rawArgs.length && !looksLikeOption(rawArgs[i + 1])) {
					i++;
				}
				continue;
			}
			if (matchesOption(arg, REPRO_SEED_ARG)) {
				if ((i + 1) < rawArgs.length) {
					i++;
				}
				continue;
			}
			filtered.add(arg);
		}
		return filtered;
	}

	private static boolean matchesOption(String token, String optionName) {
		return ("-" + optionName).equals(token) || ("--" + optionName).equals(token);
	}

	private static boolean looksLikeOption(String token) {
		return token != null && token.startsWith("-");
	}

	private static Path createUniqueDirectory(Path root, String baseName) throws IOException {
		Path candidate = root.resolve(baseName);
		int suffix = 1;
		while (Files.exists(candidate)) {
			candidate = root.resolve(baseName + "-" + suffix);
			suffix++;
		}
		Files.createDirectories(candidate);
		return candidate;
	}

	private static String sanitize(String text) {
		String s = safe(text).trim().toLowerCase(Locale.ENGLISH);
		if (s.isEmpty()) {
			return "repro";
		}
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
				out.append(c);
			}
			else {
				out.append('-');
			}
		}
		return out.toString();
	}

	private static String safe(String value) {
		return (value == null ? "" : value);
	}

	private static String joinShellTokens(List<String> tokens) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < tokens.size(); i++) {
			if (i > 0) {
				out.append(' ');
			}
			out.append(quoteShell(tokens.get(i)));
		}
		return out.toString();
	}

	private static String joinCmdTokens(List<String> tokens) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < tokens.size(); i++) {
			if (i > 0) {
				out.append(' ');
			}
			out.append(quoteCmd(tokens.get(i)));
		}
		return out.toString();
	}

	private static String quoteShell(String token) {
		if (token == null || token.isEmpty()) {
			return "''";
		}
		return "'" + token.replace("'", "'\"'\"'") + "'";
	}

	private static String quoteCmd(String token) {
		if (token == null || token.isEmpty()) {
			return "\"\"";
		}
		boolean needsQuotes = false;
		for (int i = 0; i < token.length(); i++) {
			char c = token.charAt(i);
			if (Character.isWhitespace(c) || c == '^' || c == '&' || c == '|' || c == '<' || c == '>') {
				needsQuotes = true;
				break;
			}
		}
		String escaped = token.replace("\"", "\"\"");
		return needsQuotes ? "\"" + escaped + "\"" : escaped;
	}

	/**
	 * Mutable logging handle for one repro bundle run.
	 */
	public static final class BundleSession {
		private final Path bundleDir;
		private final Path replayFile;
		private final Path statusFile;
		private final long replaySeed;

		private BundleSession(Path bundleDir, Path replayFile, Path statusFile, long replaySeed) {
			this.bundleDir = bundleDir;
			this.replayFile = replayFile;
			this.statusFile = statusFile;
			this.replaySeed = replaySeed;
		}

		public Path bundleDir() {
			return bundleDir;
		}

		public Path replayFile() {
			return replayFile;
		}

		public long replaySeed() {
			return replaySeed;
		}

		public Consumer<String> statusConsumer() {
			return this::appendStatus;
		}

		public synchronized void appendStatus(String message) {
			if ((message == null) || message.isBlank()) {
				return;
			}
			appendLine("[" + Instant.now() + "] " + message);
		}

		public synchronized void markSuccess(String message) {
			appendLine("[" + Instant.now() + "] SUCCESS " + safe(message));
		}

		public synchronized void markFailure(Throwable error) {
			if (error == null) {
				appendLine("[" + Instant.now() + "] FAILURE Unknown error");
				return;
			}
			appendLine("[" + Instant.now() + "] FAILURE " + error.getClass().getName() + ": " + safe(error.getMessage()));

			StringWriter sw = new StringWriter();
			try (PrintWriter pw = new PrintWriter(sw)) {
				error.printStackTrace(pw);
			}
			try {
				Files.writeString(bundleDir.resolve("error.log"), sw.toString(), StandardCharsets.UTF_8,
						StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
			}
			catch (IOException ioe) {
				appendLine("[" + Instant.now() + "] FAILURE Could not write error.log: " + ioe.getMessage());
			}
		}

		private void appendLine(String line) {
			try {
				Files.writeString(statusFile, line + System.lineSeparator(), StandardCharsets.UTF_8,
						StandardOpenOption.CREATE, StandardOpenOption.APPEND);
			}
			catch (IOException ioe) {
				// Last-resort fallback: avoid raising secondary errors during startup failure handling.
			}
		}
	}

	private enum LaunchKind {
		JAR,
		CLASS
	}

	private record LaunchSpec(LaunchKind kind, String launcher, String classpath) {
		private List<String> toTokens() {
			List<String> tokens = new ArrayList<>();
			if (kind == LaunchKind.JAR) {
				tokens.add("-jar");
				tokens.add(launcher);
			}
			else {
				tokens.add("-cp");
				tokens.add(classpath);
				tokens.add(launcher);
			}
			return tokens;
		}
	}
}
