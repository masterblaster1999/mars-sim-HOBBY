/*
 * Mars Simulation Project
 * SettlementChat.java
 * @date 2023-07-22
 * @author Barry Evans
 */

package com.mars_sim.console.chat.simcommand.settlement;

import java.util.List;
import java.util.Objects;

import com.mars_sim.console.chat.ChatCommand;
import com.mars_sim.console.chat.command.InteractiveChatCommand;
import com.mars_sim.console.chat.simcommand.ConnectedUnitCommand;
import com.mars_sim.console.chat.simcommand.StructuredResponse;
import com.mars_sim.console.chat.simcommand.unit.EquipmentCommand;
import com.mars_sim.console.chat.simcommand.unit.InventoryCommand;
import com.mars_sim.console.chat.simcommand.unit.MalfunctionCreateCommand;
import com.mars_sim.console.chat.simcommand.unit.PartFurnishedCommand;
import com.mars_sim.console.chat.simcommand.unit.ResourceHolderRefillCommand;
import com.mars_sim.console.chat.simcommand.unit.UnitLocationCommand;
import com.mars_sim.core.structure.Settlement;

/**
 * Represents a connection to a Settlement.
 */
public class SettlementChat extends ConnectedUnitCommand {
	public static final String SETTLEMENT_GROUP = "Settlement";

	private static final List<ChatCommand> COMMANDS = List.of(
			cmd(AirlockCommand.AIRLOCK),
			cmd(BacklogCommand.BACKLOG),
			cmd(BedCommand.BED),
			cmd(BuildingCommand.BUILDING),
			cmd(CropCommand.CROP),
			cmd(DashboardCommand.DASHBOARD),
			cmd(ExploredCommand.EXPLORED),
			cmd(FishCommand.FISH),
			cmd(AlgaeCommand.ALGAE),
			cmd(JobDemandCommand.DEMAND),
			cmd(JobProspectCommand.PROSPECT),
			cmd(JobRosterCommand.ROSTER),
			cmd(ManufactureCommand.MANUFACTURE),
			cmd(MealCommand.MEALS),
			cmd(MissionNowCommand.MISSION_NOW),
			cmd(MissionCreateCommand.MISSION),
			cmd(PeopleCommand.PEOPLE),
			cmd(LevelCommand.LEVEL),
			cmd(TradeCommand.TRADE),
			cmd(new ResourceHolderRefillCommand(SETTLEMENT_GROUP)),
			cmd(new PartFurnishedCommand(SETTLEMENT_GROUP)),
			cmd(new EquipmentCommand(SETTLEMENT_GROUP)),
			cmd(new InventoryCommand(SETTLEMENT_GROUP)),
			cmd(new UnitLocationCommand(SETTLEMENT_GROUP)),
			cmd(MalfunctionCommand.MALFUNCTION),
			cmd(new MalfunctionCreateCommand(SETTLEMENT_GROUP)),
			cmd(ResourceProcessCommand.PROCESS),
			cmd(ObjectiveCommand.OBJECTIVE),
			cmd(RadiationCommand.RADIATION),
			cmd(ResearcherCommand.RESEARCHER),
			cmd(ResourceCommand.RESOURCE),
			cmd(RobotCommand.ROBOT),
			cmd(RoleCommand.ROLE),
			cmd(ScienceCommand.SCIENCE),
			cmd(ShiftsCommand.SHIFTS),
			cmd(SiteCommand.SITE),
			cmd(StudyCommand.STUDY),
			cmd(TaskCommand.TASK),
			cmd(VehicleCommand.VEHICLE),
			cmd(WasteProcessCommand.WASTE),
			cmd(WeatherCommand.WEATHER));

	private static ChatCommand cmd(ChatCommand command) {
		return Objects.requireNonNull(command);
	}


	public SettlementChat(Settlement settlement, InteractiveChatCommand parent) {
		super(settlement, COMMANDS, parent);
	}

	@Override
	public String getIntroduction() {
		Settlement settlement = getSettlement();
		
		StructuredResponse response = new StructuredResponse();
		response.appendText("Connected to " + settlement.getName());
		
		// Reuse the dashboard
		DashboardCommand.DASHBOARD.generatedDashboard(settlement, response);
		
		return response.getOutput();
	}

	public Settlement getSettlement() {
		return (Settlement) getUnit();
	}
}
