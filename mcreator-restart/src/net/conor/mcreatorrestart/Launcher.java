package net.conor.mcreatorrestart;

import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.events.workspace.MCreatorLoadedEvent;
import net.mcreator.ui.MCreator;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Launcher extends JavaPlugin {
	private static final Logger LOG = LogManager.getLogger("MCreatorRestart");

	public Launcher(Plugin plugin) {
		super(plugin);
		addListener(MCreatorLoadedEvent.class,
				event -> SwingUtilities.invokeLater(() -> {
					MCreator mcreator = event.getMCreator();
					addRestartButton(mcreator);
					RestartSession.restore(mcreator);
				}));
		LOG.info("MCreator Restart plugin was loaded");
	}

	private void addRestartButton(MCreator mcreator) {
		AbstractAction restartAction = new AbstractAction(null, new RestartIcon()) {
			@Override
			public void actionPerformed(ActionEvent event) {
				restart(mcreator);
			}
		};
		restartAction.putValue(Action.SHORT_DESCRIPTION, "Restart");
		JButton button = mcreator.getToolBar().addToRightToolbar(restartAction);
		button.setText(null);
		button.setToolTipText("Restart");
	}

	private void restart(MCreator mcreator) {
		if (mcreator.getApplication().getOpenMCreatorsCount() != 1) {
			JOptionPane.showMessageDialog(mcreator,
					"Close other MCreator workspace windows before restarting.",
					"Cannot restart MCreator", JOptionPane.WARNING_MESSAGE);
			return;
		}

		int choice = JOptionPane.showConfirmDialog(mcreator,
				"Restart MCreator and reopen the current workspace?",
				"Restart MCreator", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
		if (choice != JOptionPane.YES_OPTION)
			return;

		Path workspaceFile = mcreator.getWorkspace().getFileManager().getWorkspaceFile().toPath().toAbsolutePath();
		Path javaHome = Path.of(System.getProperty("java.home")).toAbsolutePath();
		Path installationDirectory = javaHome.getParent();
		Path javaw = javaHome.resolve("bin").resolve("javaw.exe");
		Path mcreatorExecutable = installationDirectory == null
				? null
				: installationDirectory.resolve("mcreator.exe");
		Path pluginDirectory = getPlugin().getFile().toPath().toAbsolutePath();

		if (!Files.isRegularFile(workspaceFile) || mcreatorExecutable == null
				|| !Files.isRegularFile(mcreatorExecutable) || !Files.isRegularFile(javaw)
				|| !Files.isDirectory(pluginDirectory)) {
			showRestartError(mcreator, "Could not locate the current workspace or MCreator installation.");
			return;
		}

		Path stateFile;
		try {
			stateFile = RestartSession.save(mcreator, workspaceFile);
		} catch (IOException | RuntimeException exception) {
			LOG.error("Could not save the MCreator session before restarting", exception);
			showRestartError(mcreator, "Could not save the open tabs before restarting: " + exception.getMessage());
			return;
		}

		Process helper;
		try {
			helper = new ProcessBuilder(javaw.toString(), "-cp", pluginDirectory.toString(),
					RestartHelper.class.getName(), Long.toString(ProcessHandle.current().pid()),
					mcreatorExecutable.toString(), workspaceFile.toString(), installationDirectory.toString())
					.directory(installationDirectory.toFile())
					.start();
		} catch (IOException exception) {
			RestartSession.discard(stateFile);
			LOG.error("Could not start the MCreator restart helper", exception);
			showRestartError(mcreator, "Could not start the restart helper: " + exception.getMessage());
			return;
		}

		if (!mcreator.closeThisMCreator(false)) {
			helper.destroyForcibly();
			RestartSession.discard(stateFile);
			LOG.warn("MCreator did not close; restart cancelled");
		}
	}

	private static void showRestartError(MCreator mcreator, String message) {
		JOptionPane.showMessageDialog(mcreator, message, "MCreator restart failed", JOptionPane.ERROR_MESSAGE);
	}
}
