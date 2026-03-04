/*
 * Mars Simulation Project
 * VehicleChat.java
 * @date 2022-06-27
 * @author Barry Evans
 */

package com.mars_sim.console.chat.simcommand.vehicle;

import java.util.List;
import java.util.Objects;

import com.mars_sim.console.chat.ChatCommand;
import com.mars_sim.console.chat.command.InteractiveChatCommand;
import com.mars_sim.console.chat.simcommand.ConnectedUnitCommand;
import com.mars_sim.console.chat.simcommand.unit.EquipmentCommand;
import com.mars_sim.console.chat.simcommand.unit.InventoryCommand;
import com.mars_sim.console.chat.simcommand.unit.MalfunctionCreateCommand;
import com.mars_sim.console.chat.simcommand.unit.MissionCommand;
import com.mars_sim.console.chat.simcommand.unit.ResourceHolderRefillCommand;
import com.mars_sim.console.chat.simcommand.unit.UnitLocationCommand;
import com.mars_sim.console.chat.simcommand.unit.UnitMalfunctionCommand;
import com.mars_sim.core.vehicle.Vehicle;

/**
 * Represents a connection to a Vehicle.
 */
public class VehicleChat extends ConnectedUnitCommand {
	public static final String VEHICLE_GROUP = "Vehicle";

	private static final List<ChatCommand> COMMANDS = List.of(
			cmd(VehicleSpecCommand.SPEC),
			cmd(AirlockCommand.AIRLOCK),
			cmd(VehicleCrewCommand.CREW),
			cmd(new ResourceHolderRefillCommand(VEHICLE_GROUP)),
			cmd(new EquipmentCommand(VEHICLE_GROUP)),
			cmd(new InventoryCommand(VEHICLE_GROUP)),
			cmd(new MissionCommand(VEHICLE_GROUP)),
			cmd(new UnitLocationCommand(VEHICLE_GROUP)),
			cmd(new UnitMalfunctionCommand(VEHICLE_GROUP)),
			cmd(new MalfunctionCreateCommand(VEHICLE_GROUP)),
			cmd(VehicleStatusCommand.STATUS));

	private static ChatCommand cmd(ChatCommand command) {
		return Objects.requireNonNull(command);
	}


	public VehicleChat(Vehicle vehicle, InteractiveChatCommand parent) {
		super(vehicle, COMMANDS, parent);
	}

	@Override
	public String getIntroduction() {
		Vehicle vehicle = getVehicle();
		
		StringBuilder sb = new StringBuilder();
		sb.append("Connected to ");
		sb.append(vehicle.getVehicleType().getName());
		sb.append(" called ");
		sb.append(vehicle.getName());
		sb.append(" based at ");
		sb.append(vehicle.getAssociatedSettlement().getName());
		
		return sb.toString();
	}

	public Vehicle getVehicle() {
		return (Vehicle) getUnit();
	}
}
