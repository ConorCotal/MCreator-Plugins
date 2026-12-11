package net.conor.mcreatorrestart;

import javax.swing.JOptionPane;
import java.io.File;
import java.io.IOException;

public final class RestartHelper {
	private RestartHelper() {
	}

	public static void main(String[] args) {
		if (args.length != 4)
			throw new IllegalArgumentException("Expected the MCreator process, executable, workspace, and install path.");

		long parentPid = Long.parseLong(args[0]);
		try {
			while (ProcessHandle.of(parentPid).map(ProcessHandle::isAlive).orElse(false))
				Thread.sleep(250);

			new ProcessBuilder(args[1], args[2])
					.directory(new File(args[3]))
					.start();
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			showError("Waiting for MCreator to close was interrupted.", exception);
		} catch (IOException exception) {
			showError("Could not start MCreator again.", exception);
		}
	}

	private static void showError(String message, Exception exception) {
		String detail = exception.getMessage();
		JOptionPane.showMessageDialog(null,
				detail == null ? message : message + System.lineSeparator() + detail,
				"MCreator restart failed", JOptionPane.ERROR_MESSAGE);
	}
}
