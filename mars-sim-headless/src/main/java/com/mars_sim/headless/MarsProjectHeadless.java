/*
 * Mars Simulation Project
 * MarsProjectHeadless.java
 * @date 2025-09-15
 * @author Manny Kung
 */

package com.mars_sim.headless;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.CommandLineParser;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.OptionGroup;
import org.apache.commons.cli.Options;
// Use the non-deprecated HelpFormatter in the new package:
import org.apache.commons.cli.help.HelpFormatter;

import com.mars_sim.console.chat.service.Credentials;
import com.mars_sim.console.chat.service.RemoteChatService;
import com.mars_sim.core.DeterministicLongRunSoakRunner;
import com.mars_sim.core.DeterministicSaveLoadSmokeRunner;
import com.mars_sim.core.Simulation;
import com.mars_sim.core.SimulationBuilder;
import com.mars_sim.core.SimulationRuntime;
import com.mars_sim.core.repro.ReproBundleManager;
import com.mars_sim.core.tool.RandomStringUtils;

/**
 * MarsProjectHeadless is the main class for starting mars-sim in purely
 * headless mode.
 */
public class MarsProjectHeadless {

    private static final String REMOTE = "remote";
    private static final String NOREMOTE = "noremote";
    private static final String DISPLAYHELP = "help";
    private static final String RESETADMIN = "resetadmin";
    private static final String LOAD_ARG = "load";
    private static final String SMOKE_SAVE_LOAD = "smoke-save-load";
    private static final String SMOKE_DIR = "smoke-dir";
    private static final String SMOKE_SEED = "smoke-seed";
    private static final String SMOKE_PULSES = "smoke-pulses";
    private static final String SOAK = "soak";
    private static final String SOAK_DIR = "soak-dir";
    private static final String SOAK_SEED = "soak-seed";
    private static final String SOAK_PULSES = "soak-pulses";
    private static final String SOAK_STALL_SECONDS = "soak-stall-seconds";
    private static final String SOAK_MAX_RUNTIME_SECONDS = "soak-max-runtime-seconds";
    private static final String SOAK_SAMPLE_PULSES = "soak-sample-pulses";
    private static final String SOAK_MAX_MEMORY_GROWTH_MB = "soak-max-memory-growth-mb";
    private static final String REPRO_BUNDLE = ReproBundleManager.REPRO_BUNDLE_ARG;
    private static final String REPRO_SEED = ReproBundleManager.REPRO_SEED_ARG;

    private static final long DEFAULT_SMOKE_SEED = 640_111L;
    private static final long DEFAULT_SMOKE_PULSES = 80L;
    private static final Duration DEFAULT_SMOKE_TIMEOUT = Duration.ofSeconds(45);
    private static final long DEFAULT_SOAK_SEED = 640_111L;
    private static final long DEFAULT_SOAK_PULSES = 5_000L;
    private static final Duration DEFAULT_SOAK_STALL_TIMEOUT = Duration.ofSeconds(180);
    private static final Duration DEFAULT_SOAK_MAX_RUNTIME = Duration.ofSeconds(1_200);
    private static final int DEFAULT_SOAK_SAMPLE_PULSES = 100;
    private static final long DEFAULT_SOAK_MAX_MEMORY_GROWTH_MB = 256L;
    private static final long BYTES_PER_MIB = 1024L * 1024L;

    /** initialized logger for this class. */
    private static final Logger logger = Logger.getLogger(MarsProjectHeadless.class.getName());

    // Location of service files
    private static final String SERVICE_DIR = "service";

    private static final String CREDENTIALS_FILE = "credentials.ser";

    /**
     * Constructor 1.
     *
     * @param args command line arguments.
     */
    public MarsProjectHeadless(String[] args) {
        logger.config("Starting " + SimulationRuntime.LONG_TITLE);
        logger.config("List of input args : " + Arrays.toString(args));

        // Initialize the simulation.
        initializeSimulation(args);
    }

    /**
     * Initializes the simulation.
     *
     * @param args the command arguments.
     * @return true if new simulation (not loaded)
     */
    private boolean initializeSimulation(String[] args) {

        boolean startServer = true;
        int serverPort = 18080;
        boolean runSmokeSaveLoad = false;
        long smokeSeed = DEFAULT_SMOKE_SEED;
        long smokePulses = DEFAULT_SMOKE_PULSES;
        Path smokeDir = Path.of("target", "deterministic-sim-fixtures", "entrypoint-smoke");
        boolean runSoak = false;
        long soakSeed = DEFAULT_SOAK_SEED;
        long soakPulses = DEFAULT_SOAK_PULSES;
        Duration soakStallTimeout = DEFAULT_SOAK_STALL_TIMEOUT;
        Duration soakMaxRuntime = DEFAULT_SOAK_MAX_RUNTIME;
        int soakSamplePulses = DEFAULT_SOAK_SAMPLE_PULSES;
        long soakMaxMemoryGrowthBytes = DEFAULT_SOAK_MAX_MEMORY_GROWTH_MB * BYTES_PER_MIB;
        Path soakDir = Path.of("target", "deterministic-sim-fixtures", "entrypoint-soak");
        boolean enableReproBundle = false;
        long reproSeed = ReproBundleManager.DEFAULT_REPRO_SEED;
        Path reproBundleRoot = ReproBundleManager.DEFAULT_BUNDLE_ROOT;

        SimulationBuilder builder = new SimulationBuilder();
        ReproBundleManager.BundleSession reproSession = null;

        Options options = new Options();
        for (Option o : builder.getCmdLineOptions()) {
            options.addOption(o);
        }

        options.addOption(Option.builder(LOAD_ARG).argName("path to simulation file").hasArg().optionalArg(true)
                .desc("Load a previously saved sim. No argument then the default is used").get());
        options.addOption(Option.builder(DISPLAYHELP)
                .desc("Help of the options").get());
        options.addOption(Option.builder(SMOKE_SAVE_LOAD)
                .desc("Run deterministic smoke test for new/save/load and exit").get());
        options.addOption(Option.builder(SMOKE_DIR).argName("path").hasArg()
                .desc("Output directory for smoke fixtures").get());
        options.addOption(Option.builder(SMOKE_SEED).argName("seed").hasArg()
                .desc("Deterministic seed for smoke run").get());
        options.addOption(Option.builder(SMOKE_PULSES).argName("pulse count").hasArg()
                .desc("Pulse budget before smoke save").get());
        options.addOption(Option.builder(SOAK)
                .desc("Run long-run deterministic soak gate and exit").get());
        options.addOption(Option.builder(SOAK_DIR).argName("path").hasArg()
                .desc("Output directory for soak artifacts").get());
        options.addOption(Option.builder(SOAK_SEED).argName("seed").hasArg()
                .desc("Deterministic seed for soak run").get());
        options.addOption(Option.builder(SOAK_PULSES).argName("pulse count").hasArg()
                .desc("Total pulse budget for soak run").get());
        options.addOption(Option.builder(SOAK_STALL_SECONDS).argName("seconds").hasArg()
                .desc("Fail soak if pulses stall beyond this duration").get());
        options.addOption(Option.builder(SOAK_MAX_RUNTIME_SECONDS).argName("seconds").hasArg()
                .desc("Fail soak if total runtime exceeds this duration").get());
        options.addOption(Option.builder(SOAK_SAMPLE_PULSES).argName("pulse interval").hasArg()
                .desc("Heap memory sampling interval in pulses").get());
        options.addOption(Option.builder(SOAK_MAX_MEMORY_GROWTH_MB).argName("MiB").hasArg()
                .desc("Maximum allowed smoothed heap growth across soak run").get());
        options.addOption(Option.builder(REPRO_BUNDLE).argName("path").hasArg().optionalArg(true)
                .desc("Export a reproducibility bundle (optional output root path)").get());
        options.addOption(Option.builder(REPRO_SEED).argName("seed").hasArg()
                .desc("Deterministic replay seed for reproducibility bundle").get());
        OptionGroup remoteGrp = new OptionGroup();
        remoteGrp.setRequired(false); // REMOTE is the internal default
        remoteGrp.addOption(Option.builder(REMOTE).argName("port number").hasArg().optionalArg(true)
                .desc("Run the remote console service [default]").get());
        remoteGrp.addOption(Option.builder(NOREMOTE)
                .desc("Do not start a remote console service").get());
        options.addOptionGroup(remoteGrp);
        options.addOption(Option.builder(RESETADMIN)
                .desc("Reset the internal admin password").get());

        CommandLineParser commandline = new DefaultParser();
        boolean resetAdmin = false;
        try {
            CommandLine line = commandline.parse(options, args);

            builder.parseCommandLine(line);

            if (line.hasOption(REMOTE)) {
                String portValue = line.getOptionValue(REMOTE);
                if (portValue != null) {
                    serverPort = Integer.parseInt(portValue);
                }
            }
            if (line.hasOption(NOREMOTE)) {
                startServer = false;
            }

            if (line.hasOption(DISPLAYHELP)) {
                usage("Available options", options);
            }
            if (line.hasOption(RESETADMIN)) {
                resetAdmin = true;
            }
            if (line.hasOption(LOAD_ARG)) {
                String simFile = line.getOptionValue(LOAD_ARG);
                if (simFile == null) {
                    simFile = Simulation.SAVE_FILE + Simulation.SAVE_FILE_EXTENSION;
                }
                builder.setSimFile(simFile);
            }
            if (line.hasOption(SMOKE_SAVE_LOAD)) {
                runSmokeSaveLoad = true;
                startServer = false;
            }
            if (line.hasOption(SOAK)) {
                runSoak = true;
                startServer = false;
            }
            if (line.hasOption(SMOKE_DIR)) {
                smokeDir = Path.of(line.getOptionValue(SMOKE_DIR));
            }
            if (line.hasOption(SMOKE_SEED)) {
                smokeSeed = Long.parseLong(line.getOptionValue(SMOKE_SEED));
            }
            if (line.hasOption(SMOKE_PULSES)) {
                smokePulses = Long.parseLong(line.getOptionValue(SMOKE_PULSES));
            }
            if (line.hasOption(SOAK_DIR)) {
                soakDir = Path.of(line.getOptionValue(SOAK_DIR));
            }
            if (line.hasOption(SOAK_SEED)) {
                soakSeed = Long.parseLong(line.getOptionValue(SOAK_SEED));
                if (soakSeed < 0L) {
                    throw new IllegalArgumentException("Value for -" + SOAK_SEED + " must be >= 0.");
                }
            }
            if (line.hasOption(SOAK_PULSES)) {
                soakPulses = Long.parseLong(line.getOptionValue(SOAK_PULSES));
                if (soakPulses <= 0L) {
                    throw new IllegalArgumentException("Value for -" + SOAK_PULSES + " must be > 0.");
                }
            }
            if (line.hasOption(SOAK_STALL_SECONDS)) {
                long stallSeconds = Long.parseLong(line.getOptionValue(SOAK_STALL_SECONDS));
                if (stallSeconds <= 0L) {
                    throw new IllegalArgumentException("Value for -" + SOAK_STALL_SECONDS + " must be > 0.");
                }
                soakStallTimeout = Duration.ofSeconds(stallSeconds);
            }
            if (line.hasOption(SOAK_MAX_RUNTIME_SECONDS)) {
                long maxRuntimeSeconds = Long.parseLong(line.getOptionValue(SOAK_MAX_RUNTIME_SECONDS));
                if (maxRuntimeSeconds <= 0L) {
                    throw new IllegalArgumentException("Value for -" + SOAK_MAX_RUNTIME_SECONDS + " must be > 0.");
                }
                soakMaxRuntime = Duration.ofSeconds(maxRuntimeSeconds);
            }
            if (line.hasOption(SOAK_SAMPLE_PULSES)) {
                soakSamplePulses = Integer.parseInt(line.getOptionValue(SOAK_SAMPLE_PULSES));
                if (soakSamplePulses <= 0) {
                    throw new IllegalArgumentException("Value for -" + SOAK_SAMPLE_PULSES + " must be > 0.");
                }
            }
            if (line.hasOption(SOAK_MAX_MEMORY_GROWTH_MB)) {
                long maxGrowthMiB = Long.parseLong(line.getOptionValue(SOAK_MAX_MEMORY_GROWTH_MB));
                if (maxGrowthMiB < 0L) {
                    throw new IllegalArgumentException("Value for -" + SOAK_MAX_MEMORY_GROWTH_MB + " must be >= 0.");
                }
                soakMaxMemoryGrowthBytes = maxGrowthMiB * BYTES_PER_MIB;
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
                String seedText = line.getOptionValue(REPRO_SEED);
                reproSeed = Long.parseLong(seedText);
                if (reproSeed < 0L) {
                    throw new IllegalArgumentException("Value for -" + REPRO_SEED + " must be >= 0.");
                }
            }
            if (runSoak && runSmokeSaveLoad) {
                throw new IllegalArgumentException("Options -" + SOAK + " and -" + SMOKE_SAVE_LOAD
                        + " are mutually exclusive.");
            }
        }
        catch (Exception e1) {
            usage("Problem with arguments: " + e1.getMessage(), options);
        }

        // Do it
        try {
            if (enableReproBundle) {
                reproSession = ReproBundleManager.createAndActivate(
                        "headless",
                        MarsProjectHeadless.class.getName(),
                        args,
                        builder,
                        reproBundleRoot,
                        reproSeed);
                logger.info("Repro bundle enabled: " + reproSession.bundleDir().toAbsolutePath());
            }

            if (runSmokeSaveLoad) {
                Consumer<String> smokeStatus = status -> {
                    if ((status != null) && !status.isBlank()) {
                        logger.config("[headless-smoke] " + status);
                    }
                };
                if (reproSession != null) {
                    smokeStatus = combineStatusConsumers(smokeStatus, reproSession.statusConsumer());
                }

                var result = DeterministicSaveLoadSmokeRunner.run(
                        "headless-entrypoint",
                        builder,
                        smokeDir,
                        smokeSeed,
                        smokePulses,
                        DEFAULT_SMOKE_TIMEOUT,
                        smokeStatus);
                logger.info("Headless smoke completed: file=" + result.saveFile()
                        + ", pulses=" + result.totalPulses()
                        + ", settlements=" + result.settlementCount()
                        + ", people=" + result.peopleCount()
                        + ", robots=" + result.robotCount());
                if (reproSession != null) {
                    reproSession.markSuccess("Headless smoke run completed.");
                }
                return true;
            }

            if (runSoak) {
                Consumer<String> soakStatus = status -> {
                    if ((status != null) && !status.isBlank()) {
                        logger.config("[headless-soak] " + status);
                    }
                };
                if (reproSession != null) {
                    soakStatus = combineStatusConsumers(soakStatus, reproSession.statusConsumer());
                }

                var result = DeterministicLongRunSoakRunner.run(
                        "headless-soak",
                        builder,
                        soakDir,
                        soakSeed,
                        soakPulses,
                        soakStallTimeout,
                        soakMaxRuntime,
                        soakSamplePulses,
                        soakMaxMemoryGrowthBytes,
                        soakStatus);
                logger.info("Headless soak completed: pulses=" + (result.finalPulse() - result.startPulse())
                        + ", durationMillis=" + result.durationMillis()
                        + ", throughputPulsesPerSecond=" + result.pulsesPerSecond()
                        + ", gcPauseMillis=" + result.gcPauseMillis()
                        + ", gcCollections=" + result.gcCollectionCount()
                        + ", heapGrowthBytes=" + result.heapGrowthBytes()
                        + ", heapPeakBytes=" + result.heapPeakBytes()
                        + ", replay=" + result.replayFile()
                        + ", metrics=" + result.metricsFile());
                if (reproSession != null) {
                    reproSession.markSuccess("Headless soak run completed.");
                }
                return true;
            }

            // Build and run the simulator
            Consumer<String> startupStatus = (reproSession == null ? null : reproSession.statusConsumer());
            var sim = builder.start(startupStatus);

			logger.config("Starting the Master Clock...");		
			sim.startClock(false);

            if (startServer) {
                startRemoteConsole(serverPort, resetAdmin);
            }
            if (reproSession != null) {
                reproSession.markSuccess("Headless startup completed.");
            }
        }
        catch (Exception e) {
            if (reproSession != null) {
                reproSession.markFailure(e);
            }
            // Catch everything
            exitWithError("Problem starting " + e.getMessage(), e);
        }

        return true;
    }

    private void usage(String message, Options options) {
        // New non-deprecated HelpFormatter (Commons CLI 1.10+)
        final HelpFormatter fmt = HelpFormatter.builder().get();
        final String header = "\n" + message + "\n";
        final String footer = "";
        try {
            fmt.printHelp("mars-sim-headless [options]", header, options, footer, true);
        } catch (IOException ioe) {
            // Fallback if printing help fails
            logger.severe(message);
            logger.severe("usage: mars-sim-headless [options]");
        }
        System.exit(1);
    }

    /**
     * Exit the simulation with an error message.
     *
     * @param message the error message.
     * @param e       the thrown exception or null if none.
     */
    private void exitWithError(String message, Exception e) {
        if (e != null) {
            logger.log(Level.SEVERE, message, e);
        }
        else {
            logger.log(Level.SEVERE, message);
        }
        System.exit(1);
    }

    /**
     * Starts the simulation instance.
     *
     * @param serverPort
     * @param changePassword
     */
    private void startRemoteConsole(int serverPort, boolean changePassword) {
        try {
            File serviceDataDir = new File(SimulationRuntime.getDataDir(), SERVICE_DIR);
            if (!serviceDataDir.exists()) {
                logger.info("Build " + serviceDataDir);
                serviceDataDir.mkdirs();
            }

            // Load the credential file
            File credFile = new File(serviceDataDir, CREDENTIALS_FILE);
            Credentials credentials = null;
            String adminPassword;
            if (credFile.exists()) {
                credentials = Credentials.load(credFile);
                if (changePassword) {
                    adminPassword = RandomStringUtils.random(8, true, true);
                    credentials.setPassword(Credentials.ADMIN, adminPassword);
                }
                else {
                    adminPassword = credentials.getPassword(Credentials.ADMIN);
                }
            }
            else {
                credentials = new Credentials(credFile);
                adminPassword = RandomStringUtils.random(8, true, true);
                credentials.addUser(Credentials.ADMIN, adminPassword);
                credentials.addUser("normal", "test456");
            }

            // This should be dropped eventually
            logger.info("User " + Credentials.ADMIN + " has password " + adminPassword);

            logger.info("Start console service on port " + serverPort);
            RemoteChatService service = new RemoteChatService(serverPort, serviceDataDir, credentials);

            service.start();
        } catch (IOException e) {
            exitWithError("Problem starting remote service", e);
        }
    }

    /**
     * The starting method for the application.
     *
     * @param args the command line arguments
     */
    public static void main(String[] args) throws IOException {

        SimulationRuntime.initialseLogging();

        // starting the simulation
        new MarsProjectHeadless(args);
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
