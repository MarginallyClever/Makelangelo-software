package com.marginallyclever.makelangelo.plotter.plottersettings;

import com.marginallyclever.convenience.W3CColorNames;
import com.marginallyclever.convenience.helpers.StringHelper;

import java.awt.Color;

/**
 * Common command generation shared by all plotter renderer styles.
 */
public class PlotterProfile {
	private final PlotterSettings settings;

	public PlotterProfile(PlotterSettings settings) {
		this.settings = settings;
	}

	/**
	 * <a href="https://marlinfw.org/docs/gcode/G000-G001.html">By convention, most G-code generators use G0 for non-extrusion movements</a>
	 * @param x destination point
	 * @param y destination point
	 * @return the formatted string
	 */
	public String getTravelToString(double x, double y) {
		return "G0 " + getPosition(x, y);
	}

	/**
	 * <a href="https://marlinfw.org/docs/gcode/G000-G001.html">By convention, most G-code generators use G0 for non-extrusion movements</a>
	 * @param x destination point
	 * @param y destination point
	 * @return the formatted string
	 */
	public String getDrawToString(double x, double y) {
		return "G1 " + getPosition(x, y);
	}

	private static String getPosition(double x, double y) {
		return "X" + StringHelper.formatDouble(x)
			+ " Y" + StringHelper.formatDouble(y);
	}

	public String getPenUpString() {
		return getString2(PlotterSettings.PEN_UP_GCODE, getListOfVariables());
	}

	public String getPenDownString() {
		return getString2(PlotterSettings.PEN_DOWN_GCODE, getListOfVariables());
	}

	private String [] getListOfVariables() {
		return new String[] {
				String.valueOf(settings.getDouble(PlotterSettings.PEN_ANGLE_UP)),
				String.valueOf(settings.getDouble(PlotterSettings.PEN_ANGLE_UP_TIME)),
				String.valueOf(settings.getDouble(PlotterSettings.FEED_RATE_TRAVEL)),
				String.valueOf(settings.getDouble(PlotterSettings.PEN_ANGLE_DOWN)),
				String.valueOf(settings.getDouble(PlotterSettings.PEN_ANGLE_DOWN_TIME)),
				String.valueOf(settings.getDouble(PlotterSettings.FEED_RATE_DRAW))
		};
	}

	/**
	 * Get a string with parameters replaced.
	 * @param key the key to look up
	 * @param params the parameters to replace in the string
	 * @return the formatted string
	 */
	private String getString2(String key, String [] params) {
		String modified = settings.getString(key);
		int n=1;
		for(String p : params) {
			modified = modified.replaceAll("%"+n, p);
			++n;
		}
		return modified;
	}

	public String getToolChangeString(int toolNumber) {
		String colorName = getColorName(toolNumber & 0xFFFFFF);
		return "M0 Ready " + colorName + " and click";
	}

	private static String getColorName(int toolNumber) {
		String name = W3CColorNames.get(new Color(toolNumber));
		if(name==null) name = "0x" + StringHelper.paddedHex(toolNumber); // display unknown RGB value as hex
		return name;
	}

	/**
	 * @return the string to send to the plotter to find home.
	 */
	public String getFindHomeString() {
		return settings.getString(PlotterSettings.FIND_HOME_GCODE);
	}
}