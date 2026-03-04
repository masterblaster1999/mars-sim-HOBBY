/**
 * Mars Simulation Project
 * Certification.java
 * @date 2023-11-08
 * @author Manny Kung
 */

package com.mars_sim.core.person.ai.training;

import com.mars_sim.core.time.MarsTime;

public class Certification {

	private int level = 0;
	private double score = 0;
	
	private String holder;
	private String trainer;
		
	private CertificationType type; 
	
	private MarsTime date;
	
	public Certification(CertificationType type) {
		this.type = type;
	}
	
	public CertificationType getCertType() {
		return type;
	}

	public int getLevel() {
		return level;
	}

	public void setLevel(int level) {
		this.level = level;
	}

	public double getScore() {
		return score;
	}

	public void setScore(double score) {
		this.score = score;
	}

	public String getHolder() {
		return holder;
	}

	public void setHolder(String holder) {
		this.holder = holder;
	}

	public String getTrainer() {
		return trainer;
	}

	public void setTrainer(String trainer) {
		this.trainer = trainer;
	}

	public MarsTime getDate() {
		return date;
	}

	public void setDate(MarsTime date) {
		this.date = date;
	}
}
