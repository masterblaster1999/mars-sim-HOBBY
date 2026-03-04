/*
 * Mars Simulation Project
 * MarsProjectHeadlessStarter.java
 * @date 2021-08-28
 * @author Manny Kung
 */

package com.mars_sim.headless;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// import org.apache.commons.lang3.StringUtils; // Deprecated APIs replaced
import org.apache.commons.lang3.Strings;

/**
 * MarsProjectHeadlessStarter is the default class for starting the mars-sim Headless jar.
 * It creates a new virtual machine with logging properties.
 */
public class MarsProjectHeadlessStarter {

//  private final static String ERROR_PREFIX = "? ";

    private static final String JAVA = "java";
    private static final String JAVA_HOME = "JAVA_HOME";
    private static final String BIN = "bin";
    private static final String ONE_WHITESPACE = " ";
    
    private static String OS = System.getProperty("os.name").toLowerCase();
    
    public static void main(String[] args) {
        // Add checking for input args
        List<String> argList = Arrays.asList(args);
        
        StringBuilder command = new StringBuilder();

        String javaHome = System.getenv(JAVA_HOME);
        
        System.out.println("      JAVA_HOME : " + javaHome);
        
//      System.out.println(" File.separator : " + File.separator);
        
        if (javaHome != null) {
            if (javaHome.contains(ONE_WHITESPACE))
                javaHome = "\"" + javaHome;

            String lastChar = javaHome.substring(javaHome.length() - 1);
            
            if (lastChar.equalsIgnoreCase(File.separator)) {
                if (javaHome.contains(BIN)) {
                    command
                    .append(javaHome)
                    .append(JAVA);
                }
                else {
                    command
                    .append(javaHome)
                    .append(BIN)
                    .append(File.separator)
                    .append(JAVA);
                }   
            }
            else {
                if (javaHome.contains(BIN)) {
                    command
                    .append(javaHome)
                    .append(File.separator)
                    .append(JAVA);
                }
                else {
                    command
                    .append(javaHome)
                    .append(File.separator)
                    .append(BIN)
                    .append(File.separator)
                    .append(JAVA);
                }       
            }
            
            if (javaHome.contains(ONE_WHITESPACE))
                command.append("\"");

//          System.out.println("      JAVA_HOME : " + javaHome);
            System.out.println("   Java Command : " + command.toString());
            
        }
        else {
            command.append(JAVA);
        }
        
        // Set up 1.5GB heap space
        command.append(" -Xmx1536m");
        
//      command.append(" --illegal-access=deny");
        
        // Check OS (use non-deprecated case-insensitive API)
        if (Strings.CI.contains(OS, "win"))
            command.append("\n --add-opens java.desktop/com.sun.java.swing.plaf.windows=ALL-UNNAMED");
        else if (Strings.CI.contains(OS, "mac"))
            command.append("\n --add-opens java.desktop/com.apple.laf=ALL-UNNAMED");
        else if (Strings.CI.contains(OS, "nix") || Strings.CI.contains(OS, "nux") || Strings.CI.contains(OS, "aix") || Strings.CI.contains(OS, "sunos"))
            command.append("\n --add-opens java.desktop/com.sun.java.swing.plaf.gtk=ALL-UNNAMED");
        
        // command.append(" -Dswing.aatext=true");
        // command.append(" -Dswing.plaf.metal.controlFont=Tahoma"); // the compiled jar
        // won't run
        // command.append(" -Dswing.plaf.metal.userFont=Tahoma"); // the compiled jar
        // won't run
        // command.append(" -generateHelp");
        // command.append(" -new");

        // Use new Shenandoah Garbage Collector from Java 12 
//      command.append(" -XX:+UnlockExperimentalVMOptions")
//          .append(" -XX:+UseShenandoahGC");
//          .append(" -Xlog:gc*");
        
        // Set up logging
        command.append("\n -Djava.util.logging.config.file=logging.properties");
        
        // The following few appends create this option string that is being used up to v3.07
        // -cp .;*;jars\*
        command.append(" -cp .")
        .append(File.pathSeparator) // File.pathSeparator is a semi-colon ';' in windows or a colon ':' in linux
        .append("*")
        .append(File.pathSeparator) // File.pathSeparator is a semi-colon ';' in windows or a colon ':' in linux
        .append("jars")
        .append(File.separator)     // File.separator is a backslash '\' in windows or a forward slash '/' in linux
        .append("*");
        // v3.1.0 started distributing a single jar binary, instead of having a hierarchy of folders and files.

        command.append(" com.mars_sim.headless.MarsProjectHeadless");

        boolean isNew = false;
        
        if (argList.isEmpty()) {
            // by default, use gui and 1.5 GB
//          command.append(" -Xms256m");
//          command.append(" -Xmx1536m");
            command.append(" -new");
        }

        else {
            
            if (hasArg(argList, "-noremote", "--noremote")) {
                command.append(" -noremote");
            }
            
            if (hasArg(argList, "-resetadmin", "--resetadmin")) {
                command.append(" -resetadmin");
            }

//          if (argList.contains("-3")) {
////             command.append(" -Xms256m");
//              command.append(" -Xmx3072m");
//          }
//          else if (argList.contains("-2.5")) {
////             command.append(" -Xms256m");
//              command.append(" -Xmx2560m");
//          }
//          else if (argList.contains("-2")) {
////             command.append(" -Xms256m");
//              command.append(" -Xmx2048m");
//          }
//          else if (argList.contains("-1.5")) {
////             command.append(" -Xms256m");
//              command.append(" -Xmx1536m");
//          }
//          else if (argList.contains("-1")) {
////             command.append(" -Xms256m");
//              command.append(" -Xmx1024m");
//          }
//          else {
//              //  use 1.5 GB by default
////             command.append(" -Xms256m");
//              command.append(" -Xmx1536m");
//          }

            if (hasArg(argList, "-help", "--help")) {
                printUsage();
                command.append(" -help");
            }

            else if (hasArg(argList, "-html", "--html")) {
                command.append(" -html");
            }

            else {
                // Check for the headless switch
                if (hasArg(argList, "-headless", "--headless"))
                    command.append(" -headless");

                // Check for the new switch
                if (hasArg(argList, "-new", "--new")) {
                    isNew = true; 
                }
                
            else if (hasLoadArg(argList)) {
                String loadFile = getLoadFile(argList);

                if (loadFile == null || loadFile.isEmpty() || loadFile.charAt(0) == '-') {
                    System.out.println("Warning: -load requires a non-empty filename; falling back to -new.");
                    isNew = true;
                }
                else {
                    // Appended the name of loadFile to the end of the command stream so that MarsProjectFX can read it.
                    command.append(" -load");
                    command.append(loadFile.contains(" ") ? " \"" + loadFile.replace("\"", "\\\"") + "\"" : " " + loadFile);
                }
            }

                else {
                    // System.out.println("Note: it's missing 'new' or 'load'. Assume you want to
                    // start a new sim now.");
                        
                    isNew = true;
                }
            }
        }

        if (isNew) {
            command.append(" -new");
            
            for (int i = 0; i < argList.size(); i++) {
                String token = argList.get(i);
                if (token == null) {
                    continue;
                }

                String s = token.trim();
                if (s.isEmpty()) {
                    continue;
                }

                if (isStartupArg(s)) {
                    i += appendStartupArg(command, s, argList, i);
                }   
            }       
        }

        if (hasArg(argList, "-noaudio", "--noaudio")) 
            command.append(" -noaudio");
        
        if (hasArg(argList, "-nogui", "--nogui")) 
            command.append(" -nogui");

        String commandStr = command.toString();
        System.out.println("Command: " + commandStr);

        try {
            // Use ProcessBuilder instead of deprecated Runtime.exec(String).
            // Tokenize the command string into arguments, honoring quotes.
            List<String> tokens = tokenizeCommand(commandStr);
            ProcessBuilder pb = new ProcessBuilder(tokens);
            // Keep stderr/stdout separate, mirroring the original two-consumer setup:
            Process process = pb.start();

            // Creating stream consumers for processes.
            StreamConsumer errorConsumer = new StreamConsumer(process.getErrorStream(), "");
            StreamConsumer outputConsumer = new StreamConsumer(process.getInputStream(), "");

            // Starting the stream consumers.
            errorConsumer.start();
            outputConsumer.start();

            process.waitFor();

            // Close stream consumers.
            errorConsumer.join();
            outputConsumer.join();

        } catch (IOException e) {
            System.out.println(e.getMessage());
        } catch (InterruptedException e1) {
            System.out.println(e1.getMessage());
            // Restore interrupted state
            Thread.currentThread().interrupt();
        } catch (Exception e2) {
            System.out.println(e2.getMessage());       
        }
    }

    private static boolean isStartupArg(String token) {
        return isNamedFlag(token, "-remote") 
                || isNamedFlag(token, "--remote") 
                || isNamedFlag(token, "-sponsor") 
                || isNamedFlag(token, "--sponsor") 
                || isNamedFlag(token, "-template") 
                || isNamedFlag(token, "--template") 
                || isNamedFlag(token, "-lat") 
                || isNamedFlag(token, "--lat") 
                || isNamedFlag(token, "-lon") 
                || isNamedFlag(token, "--lon") 
                || isNamedFlag(token, "-timeratio") 
                || isNamedFlag(token, "--timeratio") 
                || isNamedFlag(token, "-datadir")
                || isNamedFlag(token, "--datadir");
    }

    private static int appendStartupArg(StringBuilder command, String token, List<String> args, int index) {
        int indexConsumed = 0;
        String[] parts = token.split("=", 2);
        String flag = parts[0].trim();
        String value = (parts.length > 1) ? parts[1].trim() : null;

        if (value == null) {
            if (index + 1 < args.size()) {
                value = args.get(index + 1);
                if (value != null) {
                    value = value.trim();
                }

                // For non-numeric flags, avoid consuming another option as a value.
                if (!isNumericStartupArg(flag) && value != null && value.startsWith("-")) {
                    System.out.println("Warning: " + flag + " expects a value in game startup args.");
                    return indexConsumed;
                }

                if (value != null && !value.isEmpty()) {
                    indexConsumed = 1;
                }
            }
        }

        if (value == null || value.isEmpty()) {
            System.out.println("Warning: " + flag + " expects a value in game startup args.");
            return indexConsumed;
        }

        if (isNumericStartupArg(flag) && !isValidNumericStartupArg(flag, value)) {
            return indexConsumed;
        }

        command.append(" ").append(flag).append(" ").append(formatArgValue(value));
        return indexConsumed;
    }

    private static boolean isNumericStartupArg(String flag) {
        return isNamedFlag(flag, "-lat")
                || isNamedFlag(flag, "--lat")
                || isNamedFlag(flag, "-lon")
                || isNamedFlag(flag, "--lon")
                || isNamedFlag(flag, "-timeratio")
                || isNamedFlag(flag, "--timeratio");
    }

    private static boolean isValidNumericStartupArg(String flag, String value) {
        try {
            double numericValue = Double.parseDouble(value);
            if (isNamedFlag(flag, "-lat") || isNamedFlag(flag, "--lat")) {
                if (numericValue < -90d || numericValue > 90d) {
                    System.out.println("Warning: " + flag + " must be between -90 and 90: " + value);
                    return false;
                }
                return true;
            }
            if (isNamedFlag(flag, "-lon") || isNamedFlag(flag, "--lon")) {
                if (numericValue < -180d || numericValue > 180d) {
                    System.out.println("Warning: " + flag + " must be between -180 and 180: " + value);
                    return false;
                }
                return true;
            }
            if (isNamedFlag(flag, "-timeratio") || isNamedFlag(flag, "--timeratio")) {
                if (numericValue <= 0d) {
                    System.out.println("Warning: " + flag + " must be greater than 0: " + value);
                    return false;
                }
                return true;
            }
        }
        catch (NumberFormatException e) {
            System.out.println("Warning: " + flag + " value is not numeric: " + value);
        }

        return false;
    }

    private static String formatArgValue(String value) {
        if (value.contains(" ")) {
            return "\"" + value.replace("\"", "\\\"") + "\"";
        }

        return value;
    }

    private static void printUsage() {
        System.out.println("Mars Project Headless Starter");
        System.out.println("Supported usage:");
        System.out.println("  -new, --new                            start a new simulation");
        System.out.println("  -load <file>, --load <file>");
        System.out.println("  -load=<file>, --load=<file>             load a simulation save file");
        System.out.println("  -remote <host>, --remote <host>");
        System.out.println("  -sponsor <name>, --sponsor <name>");
        System.out.println("  -template <name>, --template <name>");
        System.out.println("  -lat <decimal>, --lat <decimal>         (-90 to 90)");
        System.out.println("  -lon <decimal>, --lon <decimal>         (-180 to 180)");
        System.out.println("  -timeratio <decimal>, --timeratio <dec>  (> 0)");
        System.out.println("  -datadir <path>, --datadir <path>");
        System.out.println("  -headless, --headless                   launch without Swing UI");
        System.out.println("  -html, --html                          launch in HTML mode");
        System.out.println("  -noaudio, --noaudio                    disable audio");
        System.out.println("  -nogui, --nogui                        disable GUI");
        System.out.println("  -help, --help                          show this help");
    }

    private static boolean hasLoadArg(List<String> args) {
        for (String arg : args) {
            if (arg == null) {
                continue;
            }

            String token = arg.trim();
            if (token.isEmpty()) {
                continue;
            }

            if (isLoadArg(token)) {
                return true;
            }
        }

        return false;
    }

    private static String getLoadFile(List<String> args) {
        for (int i = 0; i < args.size(); i++) {
            String token = args.get(i).trim();
            if (token.isEmpty()) {
                continue;
            }

            if (token.equals("-load") || token.equals("--load")) {
                if (i + 1 < args.size()) {
                    String fileName = args.get(i + 1);
                    return fileName == null ? "" : fileName.trim();
                }
                return "";
            }

            String loadFile = getFlagValueWithEquals(token, "-load");
            if (loadFile != null) {
                return loadFile;
            }

            loadFile = getFlagValueWithEquals(token, "--load");
            if (loadFile != null) {
                return loadFile;
            }
        }

        return null;
    }

    private static boolean isLoadArg(String token) {
        return token.equals("-load") 
                || token.equals("--load")
                || token.regionMatches(true, 0, "-load=", 0, 6)
                || token.regionMatches(true, 0, "--load=", 0, 7);
    }

    private static String getFlagValueWithEquals(String token, String flag) {
        if (token.regionMatches(true, 0, flag, 0, flag.length()) 
                && token.length() > flag.length()
                && token.charAt(flag.length()) == '=') {
            return token.substring(flag.length() + 1).trim();
        }

        return null;
    }

    private static boolean hasArg(List<String> args, String... aliases) {
        if (args == null || args.isEmpty() || aliases == null || aliases.length == 0) {
            return false;
        }

        for (String arg : args) {
            if (arg == null) {
                continue;
            }

            String token = arg.trim();
            if (token.isEmpty()) {
                continue;
            }

            for (String alias : aliases) {
                if (token.equals(alias)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean isNamedFlag(String token, String flag) {
        return token.equals(flag) 
                || token.regionMatches(true, 0, flag, 0, flag.length()) 
                    && token.length() > flag.length() 
                    && token.charAt(flag.length()) == '=';
    }

    /**
     * Tokenizes a shell-like command string into arguments for ProcessBuilder.
     * Supports:
     *  - Whitespace separation outside of quotes
     *  - Double-quoted segments to preserve spaces
     *  - Simple backslash escape for quotes inside a quoted segment (\")
     */
    private static List<String> tokenizeCommand(String command) {
        List<String> tokens = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        char quoteChar = '"';

        for (int i = 0; i < command.length(); i++) {
            char c = command.charAt(i);

            if (inQuotes) {
                if (c == '\\') {
                    // Handle simple escapes inside quotes: \" -> "
                    if (i + 1 < command.length() && command.charAt(i + 1) == quoteChar) {
                        cur.append(quoteChar);
                        i++; // skip next char
                    } else {
                        cur.append(c);
                    }
                } else if (c == quoteChar) {
                    inQuotes = false; // consume closing quote
                } else {
                    cur.append(c);
                }
            } else {
                if (c == '"' || c == '\'') {
                    inQuotes = true;
                    quoteChar = c;
                } else if (Character.isWhitespace(c)) {
                    if (cur.length() > 0) {
                        tokens.add(cur.toString());
                        cur.setLength(0);
                    }
                } else {
                    cur.append(c);
                }
            }
        }
        if (cur.length() > 0) {
            tokens.add(cur.toString());
        }
        return tokens;
    }
}
