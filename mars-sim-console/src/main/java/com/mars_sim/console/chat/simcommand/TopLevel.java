/*
 * Mars Simulation Project
 * TopLevel.java
 * @date 2022-07-17
 * @author Barry Evans
 */
package com.mars_sim.console.chat.simcommand;

import java.util.List;
import java.util.Objects;

import com.mars_sim.console.chat.ChatCommand;
import com.mars_sim.console.chat.Conversation;
import com.mars_sim.console.chat.command.ExpertCommand;
import com.mars_sim.console.chat.command.HelpCommand;
import com.mars_sim.console.chat.command.InteractiveChatCommand;
import com.mars_sim.console.chat.simcommand.settlement.FutureEventCommand;
import com.mars_sim.core.time.MarsTime;
import com.mars_sim.core.time.MasterClock;

public class TopLevel extends InteractiveChatCommand {

	private static final String PREAMBLE = "Welcome to MarsLink !\n\nFor help, enter '"
									+ HelpCommand.HELP_LONG + "' at the prompt\n";
	private static final List<ChatCommand> COMMON_COMMANDS = List.of(
			cmd(ConnectCommand.CONNECT),
			cmd(SettlementsCommand.SETTLEMENTS),
			cmd(MissionPlanCommand.MISSION_PLAN),
			cmd(MissionSummaryCommand.MISSION_SUMMARY),
			cmd(DateCommand.DATE),
			cmd(DistanceCommand.DISTANCE),
			cmd(ElevationCommand.ELEVATION),
			cmd(SunlightCommand.SUNLIGHT),
			cmd(ExpertCommand.EXPERT),
			cmd(EventCommand.EVENT),
			cmd(FutureEventCommand.FUTURE),
			cmd(DiagnosticsCommand.DIAGNOSTICS),

			// Admin commands
			cmd(new SaveCommand()),
			cmd(new StopCommand()),
			cmd(LogCommand.LOG),
			cmd(new PauseCommand()),
			cmd(new SpeedCommand()));

	private static ChatCommand cmd(ChatCommand command) {
		return Objects.requireNonNull(command);
	}
	// The command group for Simulation commands
	public static final String SIMULATION_GROUP = "Simulation";
	private static final String PROMPT_SEED = "MarsLink AI";

	public TopLevel() {
		// Toplevel does not need a keyword or short command
		super(SIMULATION_GROUP, null, null, "Top level command", PROMPT_SEED, COMMON_COMMANDS);

		setIntroduction(PREAMBLE);
	}

	@Override
	public String getPrompt(Conversation context) {
		StringBuilder prompt = new StringBuilder();
		MasterClock clock = context.getSim().getMasterClock();
		MarsTime marsClock = clock.getMarsTime();
		prompt.append("[" + clock.getMarsTime().getTruncatedDateTimeStamp());
		prompt.append(" Sol " + marsClock.getMissionSol());
		prompt.append("] ").append(PROMPT_SEED);
		return prompt.toString();
	}
}
