/*
 * Mars Simulation Project
 * RobotChat.java
 * @date 2024-08-10
 * @author Barry Evans
 */

package com.mars_sim.console.chat.simcommand.robot;

import java.util.List;
import java.util.Objects;

import com.mars_sim.console.chat.ChatCommand;
import com.mars_sim.console.chat.command.InteractiveChatCommand;
import com.mars_sim.console.chat.simcommand.ConnectedUnitCommand;
import com.mars_sim.console.chat.simcommand.unit.EquipmentCommand;
import com.mars_sim.console.chat.simcommand.unit.MalfunctionCreateCommand;
import com.mars_sim.console.chat.simcommand.unit.MissionCommand;
import com.mars_sim.console.chat.simcommand.unit.UnitLocationCommand;
import com.mars_sim.console.chat.simcommand.unit.UnitMalfunctionCommand;
import com.mars_sim.console.chat.simcommand.unit.WorkerActivityCommand;
import com.mars_sim.console.chat.simcommand.unit.WorkerAttributeCommand;
import com.mars_sim.console.chat.simcommand.unit.WorkerSkillsCommand;
import com.mars_sim.console.chat.simcommand.unit.WorkerTaskCommand;
import com.mars_sim.console.chat.simcommand.unit.WorkerWorkCommand;
import com.mars_sim.core.robot.Robot;

/**
 * Represents a connection to a Robot.
 */
public class RobotChat extends ConnectedUnitCommand {
	public static final String ROBOT_GROUP = "Robot";

	private static final List<ChatCommand> COMMANDS = List.of(
			cmd(new WorkerAttributeCommand(ROBOT_GROUP)),
			cmd(SystemCommand.SYSTEM),
			cmd(new EquipmentCommand(ROBOT_GROUP)),
			cmd(new MissionCommand(ROBOT_GROUP)),
			cmd(new WorkerSkillsCommand(ROBOT_GROUP)),
			cmd(new UnitMalfunctionCommand(ROBOT_GROUP)),
			cmd(new MalfunctionCreateCommand(ROBOT_GROUP)),
			cmd(new UnitLocationCommand(ROBOT_GROUP)),
			cmd(new WorkerActivityCommand(ROBOT_GROUP)),
			cmd(new WorkerTaskCommand(ROBOT_GROUP)),
			cmd(new WorkerWorkCommand(ROBOT_GROUP)));

	private static ChatCommand cmd(ChatCommand command) {
		return Objects.requireNonNull(command);
	}

	private Robot robot;

	public RobotChat(Robot robot, InteractiveChatCommand parent) {
		super(robot, COMMANDS, parent);
		this.robot = robot;
	}

	@Override
	public String getIntroduction() {
		StringBuilder sb = new StringBuilder();
		sb.append("Hi, I am a ");
		sb.append(robot.getRobotType());
		sb.append(" called ");
		sb.append(robot.getName());
		sb.append(" based in ");
		sb.append(robot.getSettlement().getName());
		
		return sb.toString();
	}
}
