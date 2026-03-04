/*
 * Mars Simulation Project
 * MarsProject.java
 * @date 2025-09-15
 * @author Scott Davis
 */
package com.mars_sim.ui.swing.main;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.Options;
import org.apache.commons.cli.ParseException;
import org.apache.commons.cli.help.HelpFormatter;

import com.mars_sim.core.DeterministicSaveLoadSmokeRunner;
import com.mars_sim.core.Simulation;
import com.mars_sim.core.SimulationBuilder;
import com.mars_sim.core.SimulationConfig;
import com.mars_sim.core.SimulationRuntime;
import com.mars_sim.core.configuration.Scenario;
import com.mars_sim.core.map.MapDataFactory;
import com.mars_sim.core.repro.ReproBundleManager;
import com.mars_sim.core.structure.SettlementUpdateBenchmarkRunner;
import com.mars_sim.ui.swing.MainWindow;
import com.mars_sim.ui.swing.UXDiagnostics;
import com.mars_sim.ui.swing.configeditor.SimulationConfigEditor;
import com.mars_sim.ui.swing.docking.DockingWindow;
import com.mars_sim.ui.swing.sound.AudioPlayer;
import com.mars_sim.ui.swing.tool.map.MapPanelBenchmarkRunner;
import com.mars_sim.ui.swing.tool.monitor.MonitorTableBenchmarkRunner;

/**
* MarsProject is the main class for starting mars-sim's UI mode. It creates both the
* simulation and the user interface.
*/
public class MarsProject {
	/** initialized logger for this class. */
	private static final Logger logger = Logger.getLogger(MarsProject.class.getName());

	private static final String NOAUDIO = "noaudio";
	private static final String DISPLAY_HELP = "help";
	private static final String NEW = "new";
	private static final String DOCKINGUI = "dockingui";
	private static final String CLEANUI = "cleanui";
	private static final String SANDBOX = "sandbox";
	private static final String SITE_EDITOR = "site";
	private static final String LOAD_ARG = "load";
	private static final String BENCHMARK_MAP = "benchmark-map";
	private static final String BENCHMARK_CSV = "benchmark-csv";
	private static final String BENCHMARK_COMMIT = "benchmark-commit";
	private static final String BENCHMARK_FRAMES = "benchmark-frames";
	private static final String BENCHMARK_WARMUP = "benchmark-warmup";
	private static final String BENCHMARK_WIDTH = "benchmark-width";
	private static final String BENCHMARK_HEIGHT = "benchmark-height";
	private static final String BENCHMARK_RESOLUTION = "benchmark-resolution";
	private static final String BENCHMARK_PAN_X = "benchmark-pan-x";
	private static final String BENCHMARK_PAN_Y = "benchmark-pan-y";
	private static final String BENCHMARK_MONITOR = "benchmark-monitor";
	private static final String BENCHMARK_MONITOR_CSV = "benchmark-monitor-csv";
	private static final String BENCHMARK_MONITOR_WARMUP = "benchmark-monitor-warmup";
	private static final String BENCHMARK_MONITOR_ITERATIONS = "benchmark-monitor-iterations";
	private static final String BENCHMARK_SETTLEMENT = "benchmark-settlement";
	private static final String BENCHMARK_SETTLEMENT_CSV = "benchmark-settlement-csv";
	private static final String BENCHMARK_SETTLEMENT_WARMUP = "benchmark-settlement-warmup";
	private static final String BENCHMARK_SETTLEMENT_PULSES = "benchmark-settlement-pulses";
	private static final String BENCHMARK_SETTLEMENT_ELAPSED = "benchmark-settlement-elapsed";
	private static final String SMOKE_SAVE_LOAD = "smoke-save-load";
	private static final String SMOKE_DIR = "smoke-dir";
	private static final String SMOKE_SEED = "smoke-seed";
	private static final String SMOKE_PULSES = "smoke-pulses";
	private static final String REPRO_BUNDLE = ReproBundleManager.REPRO_BUNDLE_ARG;
	private static final String REPRO_SEED = ReproBundleManager.REPRO_SEED_ARG;
	private static final String DEFAULT_BENCHMARK_CSV = "benchmark/map-panel-benchmark.csv";
	private static final String DEFAULT_MONITOR_BENCHMARK_CSV = "benchmark/monitor-table-benchmark.csv";
	private static final String DEFAULT_SETTLEMENT_BENCHMARK_CSV = "benchmark/settlement-update-benchmark.csv";
	private static final long DEFAULT_SMOKE_SEED = 640_111L;
	private static final long DEFAULT_SMOKE_PULSES = 80L;
	private static final Duration DEFAULT_SMOKE_TIMEOUT = Duration.ofSeconds(45);
	
	/** true if displaying graphic user interface. */
	private boolean useNew = false;
	private boolean useCleanUI = false;
	private boolean useSiteEditor;
	@SuppressWarnings("unused")
	private boolean isSandbox = false;
	private boolean useDockingUI = false;

	private Simulation sim;

	private String simFile;
	private boolean runBenchmarkMap;
	private boolean runBenchmarkMonitor;
	private boolean runBenchmarkSettlement;
	private boolean runSmokeSaveLoad;
	private String benchmarkMapType = MapDataFactory.DEFAULT_MAP_TYPE;
	private int benchmarkResolution = 0;
	private int benchmarkWidth = 1024;
	private int benchmarkHeight = 768;
	private int benchmarkWarmupFrames = 120;
	private int benchmarkMeasuredFrames = 360;
	private int benchmarkPanStepX = 2;
	private int benchmarkPanStepY = 0;
	private int benchmarkMonitorWarmupIterations = 30;
	private int benchmarkMonitorMeasuredIterations = 120;
	private int benchmarkSettlementWarmupPulses = 40;
	private int benchmarkSettlementMeasuredPulses = 180;
	private double benchmarkSettlementElapsedMillisols = .08D;
	private String benchmarkCommitRef = "unknown";
	private Path benchmarkCsvPath = Path.of(DEFAULT_BENCHMARK_CSV);
	private Path benchmarkMonitorCsvPath = Path.of(DEFAULT_MONITOR_BENCHMARK_CSV);
	private Path benchmarkSettlementCsvPath = Path.of(DEFAULT_SETTLEMENT_BENCHMARK_CSV);
	private Path smokeOutputDir = Path.of("target", "deterministic-sim-fixtures", "entrypoint-smoke");
	private long smokeSeed = DEFAULT_SMOKE_SEED;
	private long smokePulseBudget = DEFAULT_SMOKE_PULSES;
	private boolean enableReproBundle;
	private Path reproBundleRoot = ReproBundleManager.DEFAULT_BUNDLE_ROOT;
	private long reproSeed = ReproBundleManager.DEFAULT_REPRO_SEED;


	/**
	 * Constructor
	 */
	public MarsProject() {
		logger.config("Starting " + SimulationRuntime.LONG_TITLE);
	}

	/**
	 * Parses the argument and start the simulation.
	 * 
	 * @param args
	 */
	public void parseArgs(String[] args) {
		long startupTimer = UXDiagnostics.startTimer();
		UXDiagnostics.mark("ui.startup.begin");
				
		SimulationBuilder builder = new SimulationBuilder();
		ReproBundleManager.BundleSession reproSession = null;
		
		parseCommandArgs(builder, args);
		UXDiagnostics.mark("ui.startup.args.parsed");

		// Do it
		try {
			if (enableReproBundle) {
				reproSession = ReproBundleManager.createAndActivate(
						"ui",
						MarsProject.class.getName(),
						args,
						builder,
						reproBundleRoot,
						reproSeed);
				logger.info("Repro bundle enabled: " + reproSession.bundleDir().toAbsolutePath());
			}
			Consumer<String> reproStatus = (reproSession == null ? null : reproSession.statusConsumer());

			if (runBenchmarkMap) {
				runHeadlessMapBenchmark(builder, reproStatus);
				if (reproSession != null) {
					reproSession.markSuccess("Benchmark run completed.");
				}
				return;
			}
			if (runBenchmarkMonitor) {
				runHeadlessMonitorBenchmark(builder, reproStatus);
				if (reproSession != null) {
					reproSession.markSuccess("Monitor benchmark run completed.");
				}
				return;
			}
			if (runBenchmarkSettlement) {
				runHeadlessSettlementBenchmark(builder, reproStatus);
				if (reproSession != null) {
					reproSession.markSuccess("Settlement benchmark run completed.");
				}
				return;
			}
			if (runSmokeSaveLoad) {
				runHeadlessSaveLoadSmoke(builder, reproStatus);
				if (reproSession != null) {
					reproSession.markSuccess("UI smoke run completed.");
				}
				return;
			}

			// Use opengl...
			
			// This is very fragile logic
			String os = System.getProperty("os.name").toLowerCase(); // e.g. 'linux', 'mac os x'
			if (!os.contains("linux")) {
				System.setProperty("sun.java2d.ddforcevram", "true");
			}			

			// Preload the Config
			var simConfig = SimulationConfig.loadConfig();
			
			if (useSiteEditor) {
				logger.config("Start the Scenario Editor...");
				startScenarioEditor(builder, simConfig);
			}
			else if (simFile != null) {
				builder.setSimFile(simFile);
			}	
			
			// Go to console main menu if there is no template well-defined in the startup string
			if (!builder.isFullyDefined() && !useNew) {
				showUserChoice(builder, simConfig);
			}

			// Start the splash window
			var splashWindow = new SplashWindow();
			splashWindow.display();
			UXDiagnostics.mark("ui.startup.splash.visible");

			// Build and run the simulator
			long simBuildTimer = UXDiagnostics.startTimer();
			sim = builder.start(combineStatusConsumers(splashWindow::setStatusMessage, reproStatus));
			UXDiagnostics.markDuration("ui.startup.simulation.started", simBuildTimer, null);

			// Build main window
			splashWindow.setStatusMessage("Starting the Main Window...");
			long mainWindowTimer = UXDiagnostics.startTimer();
			if (useDockingUI) {
				DockingWindow.create(sim);
			}
			else {
				new MainWindow(useCleanUI, sim);
			}
			UXDiagnostics.markDuration("ui.startup.main_window.created", mainWindowTimer,
					"useDockingUI=" + useDockingUI);

			// Switch from Splash to main window as one
			SwingUtilities.invokeLater(splashWindow::remove);
			UXDiagnostics.mark("ui.startup.splash.removed.requested");

			logger.config("Starting the Master Clock...");		
			sim.startClock(false);
			UXDiagnostics.markDuration("ui.startup.clock.started", startupTimer, null);
			if (reproSession != null) {
				reproSession.markSuccess("UI startup completed.");
			}
		}
		catch(Exception e) {
			if (reproSession != null) {
				reproSession.markFailure(e);
			}
			// Catch everything
			exitWithError("Problem starting " + e.getMessage(), e);
		}
	}

	private void runHeadlessMapBenchmark(SimulationBuilder builder, Consumer<String> reproStatus) throws Exception {
		logger.info("Starting headless map benchmark mode.");
		System.setProperty("java.awt.headless", "true");
		Consumer<String> benchmarkStatus = message -> {
			if ((message != null) && !message.isBlank()) {
				logger.config("[benchmark] " + message);
			}
		};

		sim = builder.start(combineStatusConsumers(benchmarkStatus, reproStatus));

		try {
			var options = new MapPanelBenchmarkRunner.BenchmarkOptions(
					benchmarkCommitRef,
					benchmarkMapType,
					benchmarkResolution,
					benchmarkWidth,
					benchmarkHeight,
					benchmarkWarmupFrames,
					benchmarkMeasuredFrames,
					benchmarkPanStepX,
					benchmarkPanStepY,
					benchmarkCsvPath);
			MapPanelBenchmarkRunner.run(sim, options);
		}
		finally {
			if (sim != null) {
				sim.endSimulation();
				sim = null;
			}
		}

		logger.info("Headless map benchmark mode complete.");
		System.exit(0);
	}

	private void runHeadlessMonitorBenchmark(SimulationBuilder builder, Consumer<String> reproStatus) throws Exception {
		logger.info("Starting headless monitor benchmark mode.");
		System.setProperty("java.awt.headless", "true");
		Consumer<String> benchmarkStatus = message -> {
			if ((message != null) && !message.isBlank()) {
				logger.config("[benchmark-monitor] " + message);
			}
		};

		sim = builder.start(combineStatusConsumers(benchmarkStatus, reproStatus));
		try {
			var options = new MonitorTableBenchmarkRunner.BenchmarkOptions(
					benchmarkCommitRef,
					benchmarkMonitorWarmupIterations,
					benchmarkMonitorMeasuredIterations,
					benchmarkMonitorCsvPath);
			MonitorTableBenchmarkRunner.run(sim, options);
		}
		finally {
			if (sim != null) {
				sim.endSimulation();
				sim = null;
			}
		}

		logger.info("Headless monitor benchmark mode complete.");
		System.exit(0);
	}

	private void runHeadlessSettlementBenchmark(SimulationBuilder builder, Consumer<String> reproStatus) throws Exception {
		logger.info("Starting headless settlement benchmark mode.");
		System.setProperty("java.awt.headless", "true");
		Consumer<String> benchmarkStatus = message -> {
			if ((message != null) && !message.isBlank()) {
				logger.config("[benchmark-settlement] " + message);
			}
		};

		sim = builder.start(combineStatusConsumers(benchmarkStatus, reproStatus));
		try {
			var options = new SettlementUpdateBenchmarkRunner.BenchmarkOptions(
					benchmarkCommitRef,
					benchmarkSettlementWarmupPulses,
					benchmarkSettlementMeasuredPulses,
					benchmarkSettlementElapsedMillisols,
					benchmarkSettlementCsvPath);
			SettlementUpdateBenchmarkRunner.run(sim, options);
		}
		finally {
			if (sim != null) {
				sim.endSimulation();
				sim = null;
			}
		}

		logger.info("Headless settlement benchmark mode complete.");
		System.exit(0);
	}

	private void runHeadlessSaveLoadSmoke(SimulationBuilder builder, Consumer<String> reproStatus) throws Exception {
		logger.info("Starting deterministic UI entrypoint smoke mode.");
		System.setProperty("java.awt.headless", "true");
		Consumer<String> smokeStatus = message -> {
			if ((message != null) && !message.isBlank()) {
				logger.config("[ui-smoke] " + message);
			}
		};

		var result = DeterministicSaveLoadSmokeRunner.run(
				"ui-entrypoint",
				builder,
				smokeOutputDir,
				smokeSeed,
				smokePulseBudget,
				DEFAULT_SMOKE_TIMEOUT,
				combineStatusConsumers(smokeStatus, reproStatus));

		logger.info("UI smoke completed: file=" + result.saveFile()
				+ ", pulses=" + result.totalPulses()
				+ ", settlements=" + result.settlementCount()
				+ ", people=" + result.peopleCount()
				+ ", robots=" + result.robotCount());
		System.exit(0);
	}

	/**
	 * Goes to console for building the sim.
	 * 
	 * @param builder
	 * @param simConfig 
	 */
	private void showUserChoice(SimulationBuilder builder, SimulationConfig simConfig) {

		
		var choice = new StartUpChooser(builder.getScenarioConfig(),
										simConfig.getSettlementTemplateConfiguration(),
										simConfig.getReportingAuthorityFactory());

		switch (choice.getChoice()) {
			case StartUpChooser.EDIT_SCENARIO -> {
				logger.config("Start the Scenario Editor...");
				startScenarioEditor(builder, simConfig);
			}
			case StartUpChooser.LOAD_SIM -> {
				// Load simulation
				logger.config("Load the sim...");
				var selected = choice.getSelectedFile();
				if (selected == null) {
					selected = Simulation.SAVE_FILE + Simulation.SAVE_FILE_EXTENSION;
				}
				builder.setSimFile(selected);
			}
			case StartUpChooser.NEW_SOCIETY -> {
				// Proceed with configuring the society mode
				logger.config("Configuring the society mode...");
				
				builder.startSocietySim();					
			}
			case StartUpChooser.SCENARIO -> {
				var scenario = choice.getScenario();
				if (scenario != null) {
					builder.setScenarioName(scenario.getName());
				}
			}
			case StartUpChooser.TEMPLATE -> {
				var t = choice.getTemplate();
				if (t != null) {
					builder.setTemplate(t.getName());
					var a = choice.getAuthority();
					if (a != null) {
						builder.setSponsor(a.getName());
					}
				}
			}
			case StartUpChooser.NEW_SIM -> {
				// New simulation with default settings
			}					
			
			case StartUpChooser.EXIT -> System.exit(0);

			default -> {logger.warning("No choice made, exiting...");
						System.exit(0);}
		}
	}
	
	/**
	 * Checks what switches or arguments have been provided.
	 * 
	 * @param builder
	 * @param args
	 */
	private void parseCommandArgs(SimulationBuilder builder, String[] args) {

		Options options = new Options();
		for(Option o : builder.getCmdLineOptions()) {
			options.addOption(o);
		}

		options.addOption(Option.builder(DISPLAY_HELP)
				.desc("Display help options").get());
		options.addOption(Option.builder(NOAUDIO)
				.desc("Disable the audio").get());
		options.addOption(Option.builder(CLEANUI)
				.desc("Disable loading stored UI configurations").get());
		options.addOption(Option.builder(DOCKINGUI)
				.desc("Enable the docking UI").get());
		options.addOption(Option.builder(SANDBOX)
				.desc("Start in Sandbox Mode").get());
		options.addOption(Option.builder(NEW)
				.desc("Enable quick start").get());
		options.addOption(Option.builder(SITE_EDITOR)
				.desc("Start the Scenario Editor").get());
		options.addOption(Option.builder(LOAD_ARG).argName("path to simulation file").hasArg().optionalArg(true)
				.desc("Load the a previously saved sim. No argument default will be used.").get());
		options.addOption(Option.builder(BENCHMARK_MAP).argName("map type id").hasArg().optionalArg(true)
				.desc("Run headless map benchmark mode (optional map type, default " + MapDataFactory.DEFAULT_MAP_TYPE + ").").get());
		options.addOption(Option.builder(BENCHMARK_RESOLUTION).argName("resolution level").hasArg()
				.desc("Map resolution index for benchmark mode.").get());
		options.addOption(Option.builder(BENCHMARK_WIDTH).argName("pixels").hasArg()
				.desc("Benchmark render width in pixels.").get());
		options.addOption(Option.builder(BENCHMARK_HEIGHT).argName("pixels").hasArg()
				.desc("Benchmark render height in pixels.").get());
		options.addOption(Option.builder(BENCHMARK_WARMUP).argName("frames").hasArg()
				.desc("Warmup frames before benchmark measurement.").get());
		options.addOption(Option.builder(BENCHMARK_FRAMES).argName("frames").hasArg()
				.desc("Measured benchmark frame count.").get());
		options.addOption(Option.builder(BENCHMARK_PAN_X).argName("pixels/frame").hasArg()
				.desc("Pan delta X per frame for benchmark mode.").get());
		options.addOption(Option.builder(BENCHMARK_PAN_Y).argName("pixels/frame").hasArg()
				.desc("Pan delta Y per frame for benchmark mode.").get());
		options.addOption(Option.builder(BENCHMARK_CSV).argName("path").hasArg()
				.desc("CSV file path for benchmark output rows.").get());
		options.addOption(Option.builder(BENCHMARK_COMMIT).argName("commit ref").hasArg()
				.desc("Commit reference stored in benchmark CSV output.").get());
		options.addOption(Option.builder(BENCHMARK_MONITOR)
				.desc("Run headless monitor-table benchmark mode.").get());
		options.addOption(Option.builder(BENCHMARK_MONITOR_WARMUP).argName("iterations").hasArg()
				.desc("Warmup iterations before monitor benchmark measurement.").get());
		options.addOption(Option.builder(BENCHMARK_MONITOR_ITERATIONS).argName("iterations").hasArg()
				.desc("Measured iteration count for monitor benchmark mode.").get());
		options.addOption(Option.builder(BENCHMARK_MONITOR_CSV).argName("path").hasArg()
				.desc("CSV file path for monitor benchmark output rows.").get());
		options.addOption(Option.builder(BENCHMARK_SETTLEMENT)
				.desc("Run headless settlement pulse benchmark mode.").get());
		options.addOption(Option.builder(BENCHMARK_SETTLEMENT_WARMUP).argName("pulses").hasArg()
				.desc("Warmup pulses before settlement benchmark measurement.").get());
		options.addOption(Option.builder(BENCHMARK_SETTLEMENT_PULSES).argName("pulses").hasArg()
				.desc("Measured pulse count for settlement benchmark mode.").get());
		options.addOption(Option.builder(BENCHMARK_SETTLEMENT_ELAPSED).argName("millisols").hasArg()
				.desc("Elapsed millisols per synthetic settlement pulse in benchmark mode.").get());
		options.addOption(Option.builder(BENCHMARK_SETTLEMENT_CSV).argName("path").hasArg()
				.desc("CSV file path for settlement benchmark output rows.").get());
		options.addOption(Option.builder(SMOKE_SAVE_LOAD)
				.desc("Run deterministic smoke test for new/save/load and exit").get());
		options.addOption(Option.builder(SMOKE_DIR).argName("path").hasArg()
				.desc("Output directory for smoke fixtures").get());
		options.addOption(Option.builder(SMOKE_SEED).argName("seed").hasArg()
				.desc("Deterministic seed for smoke run").get());
		options.addOption(Option.builder(SMOKE_PULSES).argName("pulse count").hasArg()
				.desc("Pulse budget before smoke save").get());
		options.addOption(Option.builder(REPRO_BUNDLE).argName("path").hasArg().optionalArg(true)
				.desc("Export a reproducibility bundle (optional output root path)").get());
		options.addOption(Option.builder(REPRO_SEED).argName("seed").hasArg()
				.desc("Deterministic replay seed for reproducibility bundle").get());
		
		DefaultParser commandline = new DefaultParser();
		try {
			Properties defaults = readDefaults();
			CommandLine line = commandline.parse(options, args, defaults);

			builder.parseCommandLine(line);

			if (line.hasOption(NOAUDIO)) {
				// Disable all audio not just the volume
				AudioPlayer.disableAudio();
			}
			if (line.hasOption(DISPLAY_HELP)) {
				usage("See available options below", options);
			}
			useNew = line.hasOption(NEW);
			useCleanUI = line.hasOption(CLEANUI);
			useDockingUI = line.hasOption(DOCKINGUI);

			if (line.hasOption(LOAD_ARG)) {
				simFile = line.getOptionValue(LOAD_ARG);
				if (simFile == null) {
					simFile = Simulation.SAVE_FILE + Simulation.SAVE_FILE_EXTENSION;
				}
			}
			
			useSiteEditor = line.hasOption(SITE_EDITOR);
			isSandbox = line.hasOption(SANDBOX);

			runBenchmarkMap = line.hasOption(BENCHMARK_MAP);
			if (runBenchmarkMap) {
				benchmarkMapType = normalizeText(line.getOptionValue(BENCHMARK_MAP), MapDataFactory.DEFAULT_MAP_TYPE);
				benchmarkResolution = parseNonNegativeIntOption(line, BENCHMARK_RESOLUTION, benchmarkResolution);
				benchmarkWidth = parsePositiveIntOption(line, BENCHMARK_WIDTH, benchmarkWidth);
				benchmarkHeight = parsePositiveIntOption(line, BENCHMARK_HEIGHT, benchmarkHeight);
				benchmarkWarmupFrames = parseNonNegativeIntOption(line, BENCHMARK_WARMUP, benchmarkWarmupFrames);
				benchmarkMeasuredFrames = parsePositiveIntOption(line, BENCHMARK_FRAMES, benchmarkMeasuredFrames);
				benchmarkPanStepX = parseIntOption(line, BENCHMARK_PAN_X, benchmarkPanStepX);
				benchmarkPanStepY = parseIntOption(line, BENCHMARK_PAN_Y, benchmarkPanStepY);
				benchmarkCommitRef = normalizeText(line.getOptionValue(BENCHMARK_COMMIT),
						normalizeText(System.getenv("GIT_COMMIT"), "unknown"));
				benchmarkCsvPath = Path.of(normalizeText(line.getOptionValue(BENCHMARK_CSV), DEFAULT_BENCHMARK_CSV));
				useNew = true;
			}

			runBenchmarkMonitor = line.hasOption(BENCHMARK_MONITOR);
			if (runBenchmarkMonitor) {
				benchmarkMonitorWarmupIterations = parseNonNegativeIntOption(line, BENCHMARK_MONITOR_WARMUP,
						benchmarkMonitorWarmupIterations);
				benchmarkMonitorMeasuredIterations = parsePositiveIntOption(line, BENCHMARK_MONITOR_ITERATIONS,
						benchmarkMonitorMeasuredIterations);
				benchmarkMonitorCsvPath = Path.of(normalizeText(line.getOptionValue(BENCHMARK_MONITOR_CSV),
						DEFAULT_MONITOR_BENCHMARK_CSV));
				benchmarkCommitRef = normalizeText(line.getOptionValue(BENCHMARK_COMMIT),
						normalizeText(System.getenv("GIT_COMMIT"), "unknown"));
				useNew = true;
			}

			runBenchmarkSettlement = line.hasOption(BENCHMARK_SETTLEMENT);
			if (runBenchmarkSettlement) {
				benchmarkSettlementWarmupPulses = parseNonNegativeIntOption(line, BENCHMARK_SETTLEMENT_WARMUP,
						benchmarkSettlementWarmupPulses);
				benchmarkSettlementMeasuredPulses = parsePositiveIntOption(line, BENCHMARK_SETTLEMENT_PULSES,
						benchmarkSettlementMeasuredPulses);
				benchmarkSettlementElapsedMillisols = parsePositiveDoubleOption(line, BENCHMARK_SETTLEMENT_ELAPSED,
						benchmarkSettlementElapsedMillisols);
				benchmarkSettlementCsvPath = Path.of(normalizeText(line.getOptionValue(BENCHMARK_SETTLEMENT_CSV),
						DEFAULT_SETTLEMENT_BENCHMARK_CSV));
				benchmarkCommitRef = normalizeText(line.getOptionValue(BENCHMARK_COMMIT),
						normalizeText(System.getenv("GIT_COMMIT"), "unknown"));
				useNew = true;
			}

			int benchmarkModeCount = (runBenchmarkMap ? 1 : 0)
					+ (runBenchmarkMonitor ? 1 : 0)
					+ (runBenchmarkSettlement ? 1 : 0);
			if (benchmarkModeCount > 1) {
				throw new ParseException("Only one benchmark mode can be specified at a time.");
			}

			runSmokeSaveLoad = line.hasOption(SMOKE_SAVE_LOAD);
			if (runSmokeSaveLoad) {
				if (line.hasOption(SMOKE_DIR)) {
					smokeOutputDir = Path.of(normalizeText(line.getOptionValue(SMOKE_DIR), smokeOutputDir.toString()));
				}
				if (line.hasOption(SMOKE_SEED)) {
					String seedText = normalizeText(line.getOptionValue(SMOKE_SEED), Long.toString(DEFAULT_SMOKE_SEED));
					smokeSeed = Long.parseLong(seedText);
					if (smokeSeed < 0L) {
						throw new ParseException("Value for -" + SMOKE_SEED + " must be >= 0 (was " + smokeSeed + ")");
					}
				}
				if (line.hasOption(SMOKE_PULSES)) {
					smokePulseBudget = parseNonNegativeIntOption(line, SMOKE_PULSES, (int) DEFAULT_SMOKE_PULSES);
				}
				useNew = true;
			}

			if (line.hasOption(REPRO_BUNDLE)) {
				enableReproBundle = true;
				String bundlePath = line.getOptionValue(REPRO_BUNDLE);
				if ((bundlePath != null) && !bundlePath.isBlank()) {
					reproBundleRoot = Path.of(bundlePath.trim());
				}
			}
			if (line.hasOption(REPRO_SEED)) {
				enableReproBundle = true;
				String seedText = normalizeText(line.getOptionValue(REPRO_SEED),
						Long.toString(ReproBundleManager.DEFAULT_REPRO_SEED));
				reproSeed = Long.parseLong(seedText);
				if (reproSeed < 0L) {
					throw new ParseException("Value for -" + REPRO_SEED + " must be >= 0 (was " + reproSeed + ")");
				}
			}
		}
		catch (ParseException | IllegalArgumentException e) {
			usage("Problem with arguments: " + e.getMessage(), options);
		}
	}

	private static int parseIntOption(CommandLine line, String optionName, int fallback) throws ParseException {
		if (!line.hasOption(optionName)) {
			return fallback;
		}

		String raw = line.getOptionValue(optionName);
		if ((raw == null) || raw.isBlank()) {
			throw new ParseException("Missing value for -" + optionName);
		}

		try {
			return Integer.parseInt(raw.trim());
		}
		catch (NumberFormatException e) {
			throw new ParseException("Invalid integer for -" + optionName + ": " + raw);
		}
	}

	private static double parsePositiveDoubleOption(CommandLine line, String optionName, double fallback)
			throws ParseException {
		if (!line.hasOption(optionName)) {
			return fallback;
		}

		String raw = line.getOptionValue(optionName);
		if ((raw == null) || raw.isBlank()) {
			throw new ParseException("Missing value for -" + optionName);
		}

		try {
			double parsed = Double.parseDouble(raw.trim());
			if (!Double.isFinite(parsed) || (parsed <= 0D)) {
				throw new ParseException("Value for -" + optionName + " must be finite and > 0 (was " + parsed + ")");
			}
			return parsed;
		}
		catch (NumberFormatException e) {
			throw new ParseException("Invalid number for -" + optionName + ": " + raw);
		}
	}

	private static int parsePositiveIntOption(CommandLine line, String optionName, int fallback) throws ParseException {
		int parsed = parseIntOption(line, optionName, fallback);
		if (parsed <= 0) {
			throw new ParseException("Value for -" + optionName + " must be > 0 (was " + parsed + ")");
		}
		return parsed;
	}

	private static int parseNonNegativeIntOption(CommandLine line, String optionName, int fallback) throws ParseException {
		int parsed = parseIntOption(line, optionName, fallback);
		if (parsed < 0) {
			throw new ParseException("Value for -" + optionName + " must be >= 0 (was " + parsed + ")");
		}
		return parsed;
	}

	private static String normalizeText(String value, String fallback) {
		if ((value == null) || value.isBlank()) {
			return fallback;
		}
		return value.trim();
	}

	/**
	 * Reads the default properties file.
	 */
	private Properties readDefaults() {
		var props = new Properties();
		File defaultFile = new File(SimulationRuntime.getDataDir(), "default.props");
		if (defaultFile.exists()) {
			try (InputStream defaultInput = new FileInputStream(defaultFile)) {
				props.load(defaultInput);
			} catch (IOException e) {
				logger.warning("Problem reading default.props " + e.getMessage());
			}
		}
		return props;
	}

	/**
	 * Starts the scenario editor.
	 * 
	 * @param builder
	 * @param simConfig 
	 */
	private void startScenarioEditor(SimulationBuilder builder, SimulationConfig config) {
		// Start sim config editor
		SimulationConfigEditor editor = new SimulationConfigEditor(config, builder.getScenarioConfig(),
							builder.getCrewConfig());
		logger.config("Starting the Scenario Editor...");

		Scenario scenario = editor.getScenario();
		if (scenario != null) {
			builder.setScenarioName(scenario.getName());
		}
	}


	/**
	 * Prints the help options.
	 * 
	 * @param message
	 * @param options
	 */
	private void usage(String message, Options options) {
        // New non-deprecated HelpFormatter (Commons CLI 1.10+)
        final HelpFormatter fmt = HelpFormatter.builder().get();
        final String header = "\n" + message + "\n";
        final String footer = "";
        try {
            fmt.printHelp("mars-sim-ui [options]", header, options, footer, true);
        } catch (IOException ioe) {
            // Fallback if printing help fails
            logger.severe(message);
            logger.severe("usage: mars-sim-ui [options]");
        }
        System.exit(1);
	}

	/**
	 * Exits the simulation with an error message.
	 *
	 * @param message the error message.
	 * @param e       the thrown exception or null if none.
	 */
	private void exitWithError(String message, Exception e) {
		if (e != null) {
			logger.log(Level.SEVERE, message, e);
		} else {
			logger.log(Level.SEVERE, message);
		}

		if (!GraphicsEnvironment.isHeadless()) {
			JOptionPane.showMessageDialog(null, message, "Error", JOptionPane.ERROR_MESSAGE);
		}
		System.exit(1);
	}
	
	/**
	 * The main starting method for the application.
	 *
	 * @param args the command line arguments
	 */
	public static void main(String[] args) {

		SimulationRuntime.initialseLogging();
		
		// Sets text antialiasing
		System.setProperty("swing.aatext", "true");
		System.setProperty("awt.useSystemAAFontSettings", "lcd"); // for newer VMs

		// Starts the simulation
		MarsProject project = new MarsProject();
		
		// Processes the arguments
		project.parseArgs(args);
		
		logger.config("Finish processing MarsProject.");
	}

	private static Consumer<String> combineStatusConsumers(Consumer<String> first, Consumer<String> second) {
		if (first == null) {
			return second;
		}
		if (second == null) {
			return first;
		}
		return status -> {
			first.accept(status);
			second.accept(status);
		};
	}

}
