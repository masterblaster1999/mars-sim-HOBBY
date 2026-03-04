/*
 * Mars Simulation Project
 * Balance.java
 * @date 2024-10-25
 * @author Manny Kung
 */

package com.mars_sim.core.moon;

import java.io.Serializable;

import com.mars_sim.core.tool.RandomUtil;

public class Balance implements Serializable {

	private static final long serialVersionUID = 1L;

	private double runningBalance;
	
	private double monthlyOperatingExpense;

	private double monthlyIncome;

	private double lastMonthFeeCollected;

	private double lastMonthTaxCollected;

	private double lastMonthStaffExpense;

	private double lastMonthInfrastructureExpense;
	
	Balance(double pop) {
		runningBalance = RandomUtil.getRandomDouble(10, 1000) * pop;
	}
	
	public double getRunningBalance() {
		return runningBalance;
	}
	
	public void adjustRunningBalance(double amount) {
		runningBalance += amount;
	}

	public double getMonthlyOperatingExpense() {
		return monthlyOperatingExpense;
	}

	public void setMonthlyOperatingExpense(double monthlyOperatingExpense) {
		this.monthlyOperatingExpense = monthlyOperatingExpense;
	}

	public double getMonthlyIncome() {
		return monthlyIncome;
	}

	public void setMonthlyIncome(double monthlyIncome) {
		this.monthlyIncome = monthlyIncome;
	}

	public double getLastMonthFeeCollected() {
		return lastMonthFeeCollected;
	}

	public void setLastMonthFeeCollected(double lastMonthFeeCollected) {
		this.lastMonthFeeCollected = lastMonthFeeCollected;
	}

	public double getLastMonthTaxCollected() {
		return lastMonthTaxCollected;
	}

	public void setLastMonthTaxCollected(double lastMonthTaxCollected) {
		this.lastMonthTaxCollected = lastMonthTaxCollected;
	}

	public double getLastMonthStaffExpense() {
		return lastMonthStaffExpense;
	}

	public void setLastMonthStaffExpense(double lastMonthStaffExpense) {
		this.lastMonthStaffExpense = lastMonthStaffExpense;
	}

	public double getLastMonthInfrastructureExpense() {
		return lastMonthInfrastructureExpense;
	}

	public void setLastMonthInfrastructureExpense(double lastMonthInfrastructureExpense) {
		this.lastMonthInfrastructureExpense = lastMonthInfrastructureExpense;
	}
		
}
