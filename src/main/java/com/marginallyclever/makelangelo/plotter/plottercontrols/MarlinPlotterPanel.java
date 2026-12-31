package com.marginallyclever.makelangelo.plotter.plottercontrols;

import com.marginallyclever.communications.NetworkSessionEvent;

import com.marginallyclever.convenience.helpers.StringHelper;
import com.marginallyclever.makelangelo.plotter.Plotter;
import com.marginallyclever.makelangelo.plotter.PlotterEvent;
import com.marginallyclever.makelangelo.plotter.plottersettings.MachineCoordinateTransform;
import com.marginallyclever.makelangelo.plotter.plottersettings.PlotterSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.vecmath.Point2d;

/**
 * {@link MarlinPlotterPanel} is a {@link MarlinPanel} with extra
 * instructions for interaction with a plotter robot.
 * 
 * @author Dan Royer
 * @since 7.28.0
 */
public class MarlinPlotterPanel extends MarlinPanel {
	private static final Logger logger = LoggerFactory.getLogger(MarlinPlotterPanel.class);

	private static final String STR_FEEDRATE = "echo:  M203";
	private static final String STR_ACCELERATION = "echo:  M201";
	private static final String MOTOR_ENGAGE = "M17";
	private static final String MOTOR_DISENGAGE = "M18";
	private static final String STR_SET_MAX_FEEDRATE = "M203 ";
	private static final String STR_SET_STARTING_ACCELERATION= "M204 ";

	// M665 Set delta/polargraph configuration.
	private static final String M665 = "M665";

	private final Plotter myPlotter;
	private volatile MachineCoordinateTransform jobTransform;
	private boolean finishJobWhenIdle;

	public MarlinPlotterPanel(Plotter plotter, ChooseConnection chooseConnection) {
		super(chooseConnection);

		myPlotter = plotter;

		plotter.addPlotterEventListener(this::onPlotterEvent);
		addListener(event -> {
			if (event.getID() == MarlinPanelEvent.IDLE) releaseJobTransformIfIdle();
		});
	}

	public void beginJob() {
		if (jobTransform == null) {
			jobTransform = createCoordinateTransform();
		}
		finishJobWhenIdle = false;
	}

	public void finishJob() {
		if (jobTransform == null) return;
		finishJobWhenIdle = true;
		releaseJobTransformIfIdle();
	}

	public void cancelJob() {
		jobTransform = null;
		finishJobWhenIdle = false;
	}

	private void releaseJobTransformIfIdle() {
		if (finishJobWhenIdle && !hasPendingCommands()) {
			jobTransform = null;
			finishJobWhenIdle = false;
		}
	}

	public void stopListeningToPlotter() {
		myPlotter.removePlotterEventListener(this::onPlotterEvent);
	}

	private void onPlotterEvent(PlotterEvent e) {
		switch (e.type) {
			case PlotterEvent.HOME_FOUND ->
				// logger.debug("MarlinPlotterInterface heard plotter home.");
					sendFindHome();
			case PlotterEvent.POSITION ->
				// logger.debug("MarlinPlotterInterface heard plotter move.");
					sendGoto();
			case PlotterEvent.PEN_UPDOWN ->
				// logger.debug("MarlinPlotterInterface heard plotter up/down.");
					sendPenUpDown();
			case PlotterEvent.MOTORS_ENGAGED ->
				// logger.debug("MarlinPlotterInterface heard plotter engage.");
					sendEngage();
			case PlotterEvent.TOOL_CHANGE ->
				// logger.debug("MarlinPlotterInterface heard plotter tool change.");
					sendToolChange((int) e.extra);
			default -> {
			}
		}
	}

	private void sendToolChange(int toolNumber) {
		var profile = myPlotter.getSettings().getPlotterProfile();
		queueAndSendCommands(profile.getPenUpString());
		queueAndSendCommands(profile.getToolChangeString(toolNumber));

		// acceleration is set per-tool, in case different tools have custom settings.
		// Also MarlinPanel.onConnect doesn't currently access myPlotter or its settings so it can't go there.
		String accel = String.valueOf(myPlotter.getSettings().getDouble(PlotterSettings.MAX_ACCELERATION));
		queueAndSendCommands(STR_SET_STARTING_ACCELERATION+" P"+accel + " S"+accel+" T"+accel);
	}

	private void sendFindHome() {
		queueAndSendCommands(myPlotter.getSettings().getPlotterProfile().getFindHomeString());
		queueAndSendCommands("M114");
	}

	private void sendPenUpDown() {
		var profile = myPlotter.getSettings().getPlotterProfile();
		queueAndSendCommands(myPlotter.getPenIsUp()
			? profile.getPenUpString()
			: profile.getPenDownString()
		);
	}

	private void sendEngage() {
		queueAndSendCommands(myPlotter.getMotorsEngaged() ? MOTOR_ENGAGE : MOTOR_DISENGAGE);
	}

	private void sendGoto() {
		try {
			MachineCoordinateTransform transform = getCoordinateTransform();
			Point2d p = transform.applicationToMachine(myPlotter.getPos());
			var profile = myPlotter.getSettings().getPlotterProfile();
			String msg = myPlotter.getPenIsUp()
					? profile.getTravelToString(p.x, p.y)
					: profile.getDrawToString(p.x, p.y);
			queueAndSendCommands("G90" + System.lineSeparator() + msg);
		} catch (IllegalArgumentException e) {
			logger.error("Cannot send plotter position with invalid paper coordinate settings", e);
		}
	}

	private MachineCoordinateTransform getCoordinateTransform() {
		MachineCoordinateTransform activeTransform = jobTransform;
		return activeTransform != null ? activeTransform : createCoordinateTransform();
	}

	private MachineCoordinateTransform createCoordinateTransform() {
		return myPlotter.getPaper() == null
				? MachineCoordinateTransform.fromSettings(myPlotter.getSettings())
				: MachineCoordinateTransform.fromSettings(myPlotter.getSettings(), myPlotter.getPaper());
	}

	/**
	 * M665: Set POLARGRAPH plottersettings
	 * Parameters:
	 *   S[segments]  - Segments-per-second
	 *   L[left]      - Work area minimum X
	 *   R[right]     - Work area maximum X
	 *   T[top]       - Work area maximum Y
	 *   B[bottom]    - Work area minimum Y
	 *   H[length]    - Maximum belt length
	 */
	private void sendSizeUpdate() {
		var settings = myPlotter.getSettings();
		var top = settings.getDouble(PlotterSettings.LIMIT_TOP);
		var bottom = settings.getDouble(PlotterSettings.LIMIT_BOTTOM);
		var left = settings.getDouble(PlotterSettings.LIMIT_LEFT);
		var right = settings.getDouble(PlotterSettings.LIMIT_RIGHT);
		var width = right-left;
		var height = top-bottom;
		var maxLen = Math.sqrt(width*width + height*height);

		queueAndSendCommands(M665
				+" T"+StringHelper.formatDouble(top)
				+" B"+StringHelper.formatDouble(bottom)
				+" L"+StringHelper.formatDouble(left)
				+" R"+StringHelper.formatDouble(right)
				+" S"+ settings.getInteger(PlotterSettings.SEGMENTS_PER_SECOND)
				+" H"+StringHelper.formatDouble(maxLen));
	}

	/**
	 * This does not fire on the Swing EVT thread.  Be careful!  Concurrency problems may happen.
	 * @param evt the network session event
	 */
	@Override
	protected void onDataReceived(NetworkSessionEvent evt) {
		super.onDataReceived(evt);

		if(evt.flag == NetworkSessionEvent.DATA_RECEIVED) {
			String message = ((String)evt.data).trim();
			//logger.debug("MarlinPlotterInterface received '"+message.trim()+"'.");
			if ((message.startsWith("X:") || message.startsWith("Y:") || message.startsWith("Z:"))
					&& message.contains("Count")) {
				onHearM114(message);
			} else if (message.startsWith(STR_FEEDRATE)) {
				onHearFeedrate(message);
			} else if (message.startsWith(STR_ACCELERATION)) {
				onHearAcceleration(message);
			}
		}
	}

	// format is normally X:0.00 Y:270.00 Z:0.00 Count X:0 Y:0 Z:0 U:0 V:0 W:0
	// trim everything after and including "Count", then read the state data.
	protected void onHearM114(String message) {
		try {
			int countIndex = message.indexOf("Count");
			if (countIndex < 0) throw new IllegalArgumentException("M114 response missing Count section");

			MachineCoordinateTransform transform = getCoordinateTransform();
			Point2d machinePosition = transform.applicationToMachine(myPlotter.getPos());
			boolean hasPosition = false;
			String[] majorParts = message.substring(0, countIndex).trim().split("\\s+");
			for (String part : majorParts) {
				int colonIndex = part.indexOf(':');
				String axis = colonIndex < 0 ? part : part.substring(0, colonIndex);
				boolean isX = axis.equalsIgnoreCase("X");
				boolean isY = axis.equalsIgnoreCase("Y");
				if (!isX && !isY && !axis.equalsIgnoreCase("Z") && !axis.matches("(?i)E\\d*")) continue;
				if (colonIndex < 0 || colonIndex == part.length() - 1) {
					throw new IllegalArgumentException("M114 response has an invalid axis value");
				}

				double value = Double.parseDouble(part.substring(colonIndex + 1));
				if (!Double.isFinite(value)) throw new IllegalArgumentException("M114 axis value is not finite");
				if (isX) machinePosition.x = value;
				if (isY) machinePosition.y = value;
				if (isX || isY) hasPosition = true;
			}
			if (!hasPosition) throw new IllegalArgumentException("M114 response has no X or Y position");

			Point2d applicationPosition = transform.machineToApplication(machinePosition);
			myPlotter.setPosFromFeedback(applicationPosition.x, applicationPosition.y);
		} catch (IllegalArgumentException e) {
			logger.warn("M114 problem, continuing anyway: {}", message);
		}
	}

	// format is "echo: M201 X5400.00 Y5400.00 Z5400.00"
	// I only care about the x value when reading.
	protected void onHearAcceleration(String message) {
		try {
			String position = message.substring(STR_ACCELERATION.length());
			String[] parts = position.split("\s");
			if (parts.length != 4)
				throw new Exception("M201 format bad: " + message);
			double v = Double.parseDouble(parts[1].substring(1));
			logger.debug("MarlinPlotterInterface found acceleration {}", v);
			myPlotter.getSettings().setDouble(PlotterSettings.MAX_ACCELERATION,v);
		} catch (Exception e) {
			logger.warn("M201 problem, continuing anyway: {}", message);
		}
	}

	// format is "echo: M203 X5400.00 Y5400.00 Z5400.00"
	// I only care about the x value when reading.
	protected void onHearFeedrate(String message) {
		try {
			String position = message.substring(STR_FEEDRATE.length());
			String[] parts = position.split("\s");
			if (parts.length != 4)
				throw new Exception("M203 format bad: " + message);
			double v = Double.parseDouble(parts[1].substring(1));
			logger.debug("MarlinPlotterInterface found feedrate {}", v);
			myPlotter.getSettings().setDouble(PlotterSettings.FEED_RATE_DRAW,v);
		} catch (Exception e) {
			logger.warn("M203 problem, continuing anyway: {}", message);
		}
	}
}
