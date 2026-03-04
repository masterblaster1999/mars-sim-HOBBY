/*
 * Mars Simulation Project
 * PersonChat.java
 * @date 2023-06-14
 * @author Barry Evans
 */

package com.mars_sim.console.chat.simcommand.person;

import java.util.List;
import java.util.Objects;

import com.mars_sim.console.chat.ChatCommand;
import com.mars_sim.console.chat.command.InteractiveChatCommand;
import com.mars_sim.console.chat.simcommand.ConnectedUnitCommand;
import com.mars_sim.console.chat.simcommand.unit.EquipmentCommand;
import com.mars_sim.console.chat.simcommand.unit.InventoryCommand;
import com.mars_sim.console.chat.simcommand.unit.MissionCommand;
import com.mars_sim.console.chat.simcommand.unit.UnitLocationCommand;
import com.mars_sim.console.chat.simcommand.unit.WorkerActivityCommand;
import com.mars_sim.console.chat.simcommand.unit.WorkerAttributeCommand;
import com.mars_sim.console.chat.simcommand.unit.WorkerSkillsCommand;
import com.mars_sim.console.chat.simcommand.unit.WorkerTaskCommand;
import com.mars_sim.console.chat.simcommand.unit.WorkerWorkCommand;
import com.mars_sim.core.person.Person;

/**
 * A connect to a Person object.
 */
public class PersonChat extends ConnectedUnitCommand {

	public static final String PERSON_GROUP = "Person";

	private static final List<ChatCommand> COMMANDS = List.of(
			cmd(new WorkerAttributeCommand(PERSON_GROUP)),
			cmd(BedCommand.BED),
			cmd(CareerCommand.FRIEND),
			cmd(ProfileCommand.PROFILE),
			cmd(LoadingCommand.LOADING),
			cmd(EvaCommand.EVA),
			cmd(FriendCommand.FRIEND),
			cmd(PersonResetCommand.RESET),
			cmd(JobProspectCommand.JOB_PROSPECT),
			cmd(new EquipmentCommand(PERSON_GROUP)),
			cmd(new UnitLocationCommand(PERSON_GROUP)),
			cmd(new InventoryCommand(PERSON_GROUP)),
			cmd(new MissionCommand(PERSON_GROUP)),
			cmd(new PersonHealthCommand()),
			cmd(new PersonTrainingCommand()),
			cmd(ResuscitationCommand.RESURRECT),
			cmd(RoleProspectCommand.ROLE_PROSPECT),
			cmd(SleepCommand.SLEEP),
			cmd(SocialCommand.SOCIAL),
			cmd(StatusCommand.STATUS),
			cmd(StudyCommand.STUDY),
			cmd(new WorkerActivityCommand(PERSON_GROUP)),
			cmd(new WorkerTaskCommand(PERSON_GROUP)),
			cmd(new WorkerWorkCommand(PERSON_GROUP)),
			cmd(new WorkerSkillsCommand(PERSON_GROUP)));

	private static ChatCommand cmd(ChatCommand command) {
		return Objects.requireNonNull(command);
	}
		
	
	public PersonChat(Person person, InteractiveChatCommand parent) {
		super(person, COMMANDS, parent);
	}

	/**
	 * Repeats the status command.
	 */
	@Override
	public String getIntroduction() {
		return StatusCommand.getStatus(getPerson());
	}

	public Person getPerson() {
		return (Person) getUnit();
	}
}
