package net.conor.mcreatorupdates;

import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.events.workspace.MCreatorClosedEvent;
import net.mcreator.plugin.events.workspace.MCreatorLoadedEvent;
import net.mcreator.preferences.PreferencesManager;
import net.mcreator.preferences.entries.BooleanEntry;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.MCreatorApplication;
import net.mcreator.ui.init.L10N;
import net.mcreator.ui.notifications.NotificationsRenderer;
import net.java.balloontip.BalloonTip;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class Launcher extends JavaPlugin {
	private static final Logger LOG = LogManager.getLogger("DisableMCreatorUpdateNotice");
	private static final int FILTER_INTERVAL_MS = 100;

	private final Field notificationTipsField;
	private final Map<MCreator, Timer> notificationFilters = new IdentityHashMap<>();

	public Launcher(Plugin plugin) {
		super(plugin);

		try {
			notificationTipsField = NotificationsRenderer.class.getDeclaredField("tips");
			notificationTipsField.setAccessible(true);
		} catch (NoSuchFieldException exception) {
			throw new IllegalStateException("MCreator's notification renderer changed; update notices cannot be filtered.",
					exception);
		}

		BooleanEntry updateNotice = PreferencesManager.PREFERENCES.notifications.checkAndNotifyForUpdates;
		BooleanEntry patchNotice = PreferencesManager.PREFERENCES.notifications.checkAndNotifyForPatches;
		if (Boolean.TRUE.equals(updateNotice.get()) || Boolean.TRUE.equals(patchNotice.get())) {
			updateNotice.set(false);
			patchNotice.set(false);
			PreferencesManager.savePreferences();
		}

		addListener(MCreatorLoadedEvent.class,
				event -> SwingUtilities.invokeLater(() -> startFiltering(event.getMCreator())));
		addListener(MCreatorClosedEvent.class,
				event -> SwingUtilities.invokeLater(() -> stopFiltering(event.getMCreator())));
		LOG.info("MCreator release update notifications are disabled");
	}

	private void startFiltering(MCreator mcreator) {
		if (notificationFilters.containsKey(mcreator))
			return;

		Timer timer = new Timer(FILTER_INTERVAL_MS, event -> suppressUpdateNotice(mcreator));
		timer.setCoalesce(true);
		notificationFilters.put(mcreator, timer);
		timer.start();
		suppressUpdateNotice(mcreator);
	}

	private void stopFiltering(MCreator mcreator) {
		Timer timer = notificationFilters.remove(mcreator);
		if (timer != null)
			timer.stop();
	}

	private void suppressUpdateNotice(MCreator mcreator) {
		var updateInfo = MCreatorApplication.WEB_API.getUpdateInfo();
		if (updateInfo == null)
			return;

		List<String> expectedMessages = new ArrayList<>();
		if (updateInfo.isNewUpdateAvailable()) {
			expectedMessages.add(normalizeText(L10N.t("notification.update_available.msg",
					net.mcreator.Launcher.version.major,
					updateInfo.getLatestMajor())));
		} else if (updateInfo.isNewPatchAvailable()) {
			expectedMessages.add(normalizeText(L10N.t("notification.patch_available.msg",
					net.mcreator.Launcher.version.major,
					net.mcreator.Launcher.version.build,
					updateInfo.getLatestPatchVersion())));
		}
		if (expectedMessages.isEmpty())
			return;

		try {
			Object fieldValue = notificationTipsField.get(mcreator.getNotificationsRenderer());
			if (!(fieldValue instanceof List<?> tips)) {
				LOG.error("MCreator notification renderer returned an unexpected notification list");
				stopFiltering(mcreator);
				return;
			}

			for (int index = tips.size() - 1; index >= 0; index--) {
				if (!(tips.get(index) instanceof BalloonTip tip)
						|| expectedMessages.stream().noneMatch(message -> containsText(tip.getContents(), message)))
					continue;

				tip.closeBalloon();
				tips.remove(index);
				if (index == tips.size() && index > 0)
					((BalloonTip) tips.get(index - 1)).setVisible(true);
				LOG.info("Suppressed MCreator update notice");
			}
		} catch (IllegalAccessException exception) {
			LOG.error("Could not inspect MCreator notifications; update notices may remain visible", exception);
			stopFiltering(mcreator);
		}
	}

	private static boolean containsText(Component component, String expectedMessage) {
		if (component instanceof JLabel label && normalizeText(label.getText()).contains(expectedMessage))
			return true;

		if (component instanceof Container container) {
			for (Component child : container.getComponents()) {
				if (containsText(child, expectedMessage))
					return true;
			}
		}
		return false;
	}

	private static String normalizeText(String text) {
		return text.replaceAll("<[^>]*>", " ")
				.replace("&nbsp;", " ")
				.replace("&amp;", "&")
				.replaceAll("\\s+", " ")
				.trim();
	}
}
