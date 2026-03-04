/*
 * Mars Simulation Project
 * ReadGameData.java
 * @date 2021-11-29
 * @author Manny Kung
 */

package com.mars_sim.fxgl.data;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mars_sim.core.logging.SimLogger;

public class ReadGameData {
	/** default logger. */
	private static final SimLogger logger = SimLogger.getLogger(ReadGameData.class.getName());
	private static final int EXPECTED_DATA_LINES = 7;
	private static final String DEFAULT_NICKNAME = "<nickname>";
	private static final List<String> DEFAULT_DATA = List.of(
			DEFAULT_NICKNAME, "0", "1", "0", "0", "0", "0");
	private static final int FIRST_NUMERIC_INDEX = 1;

     /*
        data format:
            #0: nickname
            #1: score
            #2: pointOperation level
            #3: machineOperation level
            #4: excavatorOperation level
            #5: mineOperation level
            #6: factoryOperation level
     */

	private ReadGameData() {
	}

    public static Optional<List<String>> readData() {
    	File dataFile = DataFile.dataFile();
    	Path dataPath = dataFile.toPath();
        try {
            ensureDataFileExists(dataFile);

            List<String> normalizedData = readAndNormalize(dataPath);
            List<String> repairedData = sanitize(normalizedData);
            if (!normalizedData.equals(repairedData)) {
            	logger.warning(null, 1_000, "Game data file malformed or incomplete. Repairing with defaults.");
            	writeDataFile(dataFile, repairedData);
            }

            if (!isValid(repairedData)) {
            	logger.severe(null, "Game data could not be recovered after normalization.");
            	return Optional.empty();
            }

            return Optional.of(List.copyOf(repairedData));
        } catch (IOException e) {
        	logger.severe(null, "Problem with game data file: ", e);
        	return Optional.empty();
        }
    }

    private static void ensureDataFileExists(File file) throws IOException {
    	Path dataPath = file.toPath();
    	Path parent = dataPath.getParent();
    	if (parent != null) {
    		Files.createDirectories(parent);
    	}

    	// If data.txt does not exist it will be created and filled with initial values.
    	if (!Files.exists(dataPath)) {
    		writeDataFile(file, DEFAULT_DATA);
    	}
    }

    private static void writeDataFile(File file, List<String> data) throws IOException {
    	Path dataPath = file.toPath();
    	if (file.exists() && !file.canWrite()) {
    		boolean canRewrite = file.setWritable(true);
    		if (!canRewrite) {
    			logger.warning(null, "Could not make data.txt writable for reinitialization.");
    		}
    	}
    	Files.write(dataPath, data, StandardCharsets.UTF_8,
    			StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);

    	setReadOnly(file);
    }

    private static void setReadOnly(File file) {
    	boolean writable = file.setWritable(false);
    	if (writable) {
    		logger.info(null, "data.txt switched to read-only");
    	}
    	else {
    		logger.info(null, "Could not switch data.txt to read-only");
    	}
    }

    private static List<String> readAndNormalize(Path dataPath) throws IOException {
    	return normalize(Files.readAllLines(dataPath, StandardCharsets.UTF_8));
    }

    private static List<String> normalize(List<String> data) {
    	List<String> result = new ArrayList<>(data.size());
    	for (String line : data) {
    		result.add(line == null ? "" : line.trim());
    	}
    	return result;
    }

    private static List<String> sanitize(List<String> data) {
    	List<String> repaired = new ArrayList<>(DEFAULT_DATA);

    	if (data != null && !data.isEmpty()) {
    		String nickname = removeUtf8Bom(data.get(0));
    		if (!nickname.isEmpty()) {
    			repaired.set(0, nickname);
    		}
    	}

    	if (data != null) {
    		for (int i = FIRST_NUMERIC_INDEX; i < EXPECTED_DATA_LINES && i < data.size(); i++) {
    			Integer parsed = tryParseNonNegativeInt(data.get(i));
    			if (parsed != null) {
    				repaired.set(i, Integer.toString(parsed));
    			}
    		}
    	}

    	return repaired;
    }

    private static String removeUtf8Bom(String value) {
    	if (value == null || value.isEmpty()) {
    		return "";
    	}
    	if (value.charAt(0) == '\uFEFF') {
    		return value.substring(1).trim();
    	}
    	return value;
    }

    private static Integer tryParseNonNegativeInt(String value) {
    	try {
    		int parsed = Integer.parseInt(value);
    		return parsed < 0 ? null : parsed;
    	}
    	catch (NumberFormatException ex) {
    		return null;
    	}
    }

    private static boolean isValid(List<String> data) {
    	if (data == null || data.size() != EXPECTED_DATA_LINES) {
    		return false;
    	}

    	if (data.get(0).isEmpty()) {
    		return false;
    	}

    	for (int i = FIRST_NUMERIC_INDEX; i < EXPECTED_DATA_LINES; i++) {
    		try {
    			int parsed = Integer.parseInt(data.get(i));
    			if (parsed < 0) {
    				return false;
    			}
    		}
    		catch (NumberFormatException ex) {
    			return false;
    		}
    	}

    	return true;
    }
}
