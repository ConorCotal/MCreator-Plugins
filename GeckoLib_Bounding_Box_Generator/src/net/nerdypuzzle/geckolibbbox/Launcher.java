package net.nerdypuzzle.geckolibbbox;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.MCREvent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import com.google.gson.JsonParseException;

public class Launcher extends JavaPlugin {
	private static final Logger LOGGER = Logger.getLogger(Launcher.class.getName());
	private static final String BUTTON_NAME = "geckolibGenerateBoundingBoxes";
	private static final String RESET_BUTTON_NAME = "geckolibResetBoundingBoxes";
	private static final String NAMES_BUTTON_NAME = "geckolibShowCubeNames";
	private static final String RAYCAST_CHECKBOX_NAME = "geckolibUseBoundingBoxesForRaycast";
	private static final String RAYCAST_SETTINGS_PATH = "geckolibbbox/raycast-enabled.txt";
	private static final String MODEL_SELECTION_LISTENER_PROPERTY = "geckolibbboxModelSelectionListener";
	private static final String STATE_CONTAINER_LISTENER_PROPERTY = "geckolibbboxStateContainerListener";

	public Launcher(Plugin plugin) {
		super(plugin);
		try {
			Class<?> eventType = Class.forName("net.mcreator.plugin.events.ui.ModElementGUIEvent$BeforeLoading");
			addListener(eventType, this::onBeforeLoading);
		} catch (ClassNotFoundException e) {
			throw new IllegalStateException("MCreator GUI loading event was not found", e);
		}
	}

	private void onBeforeLoading(MCREvent event) {
		Object gui;
		try {
			Object eventObject = event.getClass().getMethod("getModElementGUI").invoke(event);
			gui = eventObject;
		} catch (ReflectiveOperationException e) {
			LOGGER.log(Level.SEVERE, "Could not obtain the mod element editor from MCreator", e);
			return;
		}

		if (gui == null || !gui.getClass().getName().endsWith(".AnimatedBlockGUI"))
			return;

		Object editor = gui;
		SwingUtilities.invokeLater(() -> addButton(editor));
	}

	private void addButton(Object editor) {
		try {
			Field listField = findField(editor.getClass(), "boundingBoxList");
			listField.setAccessible(true);
			Object boundingBoxList = listField.get(editor);
			if (!(boundingBoxList instanceof Container container))
				throw new IllegalStateException("Animated block bounding box list is not a Swing container");

			JButton addButton = findAddButton(container);
			if (addButton == null || addButton.getParent() == null)
				throw new IllegalStateException("Could not find the existing Add bounding box button");

			JButton generateButton = findButton(container, BUTTON_NAME);
			boolean addGenerateButton = generateButton == null;
			if (addGenerateButton)
				generateButton = new JButton("Generate bounding boxes");
			generateButton.setName(BUTTON_NAME);
			generateButton.setToolTipText("Create one axis-aligned box for each cube in the selected GeckoLib model");
			for (java.awt.event.ActionListener listener : generateButton.getActionListeners())
				generateButton.removeActionListener(listener);
			generateButton.addActionListener(event -> generate(editor, boundingBoxList));

			JButton resetButton = findButton(container, RESET_BUTTON_NAME);
			boolean addResetButton = resetButton == null;
			if (addResetButton)
				resetButton = new JButton("Reset bounding boxes");
			resetButton.setName(RESET_BUTTON_NAME);
			resetButton.setToolTipText("Reset the list to one full-size 16x16x16 bounding box");
			for (java.awt.event.ActionListener listener : resetButton.getActionListeners())
				resetButton.removeActionListener(listener);
			resetButton.addActionListener(event -> reset(editor, boundingBoxList));

			JButton namesButton = findButton(container, NAMES_BUTTON_NAME);
			boolean addNamesButton = namesButton == null;
			if (addNamesButton)
				namesButton = new JButton("Show cube names");
			namesButton.setName(NAMES_BUTTON_NAME);
			namesButton.setToolTipText("Show the generated box-to-cube name mapping from the selected model");
			for (java.awt.event.ActionListener listener : namesButton.getActionListeners())
				namesButton.removeActionListener(listener);
			namesButton.addActionListener(event -> showCubeNames(editor));

			JCheckBox raycastCheckBox = findCheckBox(container, RAYCAST_CHECKBOX_NAME);
			boolean addRaycastCheckBox = raycastCheckBox == null;
			if (addRaycastCheckBox)
				raycastCheckBox = new JCheckBox("Use bounding boxes for raycast");
			raycastCheckBox.setName(RAYCAST_CHECKBOX_NAME);
			Path selectedModel = null;
			try {
				selectedModel = getSelectedModel(editor);
			} catch (ReflectiveOperationException | RuntimeException e) {
				LOGGER.log(Level.SEVERE, "Could not read the selected geometry while configuring raycast shape", e);
				showError(editor, "Could not read the selected model for raycast configuration: " + e.getMessage());
			}
			raycastCheckBox.setEnabled(selectedModel != null);
			raycastCheckBox.setToolTipText(selectedModel == null
					? "Select a GeckoLib model before configuring raycast shape"
					: "Use this block's bounding boxes as its interaction/raycast shape");
			if (selectedModel != null) {
				try {
					raycastCheckBox.setSelected(isRaycastEnabled(editor, selectedModel, getRegistryId(editor, selectedModel)));
				} catch (IOException | ReflectiveOperationException | RuntimeException e) {
					LOGGER.log(Level.SEVERE, "Could not read the saved bounding-box raycast setting", e);
					showError(editor, "Could not read the saved raycast setting: " + e.getMessage());
					raycastCheckBox.setEnabled(false);
				}
			}
			for (java.awt.event.ActionListener listener : raycastCheckBox.getActionListeners())
				raycastCheckBox.removeActionListener(listener);
			JCheckBox activeRaycastCheckBox = raycastCheckBox;
			activeRaycastCheckBox.addActionListener(event -> updateRaycastSetting(editor, activeRaycastCheckBox));
			bindModelSelection(editor, activeRaycastCheckBox);

			if (addGenerateButton || addResetButton || addNamesButton || addRaycastCheckBox)
				insertBeside(addButton, generateButton, resetButton, namesButton, raycastCheckBox);
			installStateBoundingBoxControls(editor);
		} catch (ReflectiveOperationException | RuntimeException e) {
			LOGGER.log(Level.SEVERE, "Could not add the bounding box generator button", e);
			showError(editor, "Could not add the bounding box generator button: " + e.getMessage());
		}
	}

	private void installStateBoundingBoxControls(Object editor) throws ReflectiveOperationException {
		Field stateListField = findField(editor.getClass(), "blockstateList");
		stateListField.setAccessible(true);
		Object stateList = stateListField.get(editor);
		if (stateList == null)
			return;
		if (!(stateList instanceof Container container))
			throw new IllegalStateException("Animated block state list is not a Swing container");
		installStateControlsInTree(editor, container);
		observeStateListContainers(editor, container);
	}

	private void observeStateListContainers(Object editor, Container container) {
		if (container instanceof JComponent component
				&& Boolean.TRUE.equals(component.getClientProperty(STATE_CONTAINER_LISTENER_PROPERTY)))
			return;
		if (container instanceof JComponent component)
			component.putClientProperty(STATE_CONTAINER_LISTENER_PROPERTY, Boolean.TRUE);
		container.addContainerListener(new ContainerAdapter() {
			@Override
			public void componentAdded(ContainerEvent event) {
				SwingUtilities.invokeLater(() -> {
					Component child = event.getChild();
					if (child instanceof Container nested) {
						installStateControlsInTree(editor, nested);
						observeStateListContainers(editor, nested);
					}
				});
			}
		});
		for (Component child : container.getComponents()) {
			if (child instanceof Container nested)
				observeStateListContainers(editor, nested);
		}
	}

	private void installStateControlsInTree(Object editor, Container container) {
		if (container.getClass().getName().equals("net.nerdypuzzle.geckolib.parts.blockstate_list.JBlockstateListEntry")) {
			try {
				installStateControls(editor, container);
			} catch (ReflectiveOperationException | RuntimeException e) {
				LOGGER.log(Level.SEVERE, "Could not add bounding-box controls to an animated blockstate", e);
				showError(editor, "Could not add bounding-box controls to a blockstate: " + e.getMessage());
			}
		}
		for (Component child : container.getComponents()) {
			if (child instanceof Container nested)
				installStateControlsInTree(editor, nested);
		}
	}

	private void installStateControls(Object editor, Container stateEntry) throws ReflectiveOperationException {
		Field listField = findField(stateEntry.getClass(), "boundingBoxList");
		listField.setAccessible(true);
		Object boundingBoxList = listField.get(stateEntry);
		if (!(boundingBoxList instanceof Container container))
			throw new IllegalStateException("Blockstate bounding box list is not a Swing container");
		JButton addButton = findAddButton(container);
		if (addButton == null || addButton.getParent() == null)
			throw new IllegalStateException("Could not find Add bounding box in a blockstate");

		String id = Integer.toHexString(System.identityHashCode(stateEntry));
		String generateName = "geckolibGenerateStateBoundingBoxes_" + id;
		String resetName = "geckolibResetStateBoundingBoxes_" + id;
		String namesName = "geckolibShowStateCubeNames_" + id;
		if (hasButton(container, generateName) && hasButton(container, resetName) && hasButton(container, namesName))
			return;

		JButton generateButton = new JButton("Generate bounding boxes");
		generateButton.setName(generateName);
		generateButton.setToolTipText("Generate boxes for this blockstate's selected GeckoLib model");
		generateButton.addActionListener(event -> generateForState(editor, stateEntry, boundingBoxList));

		JButton resetButton = new JButton("Reset bounding boxes");
		resetButton.setName(resetName);
		resetButton.setToolTipText("Reset this blockstate to one full 16x16x16 box");
		resetButton.addActionListener(event -> reset(editor, boundingBoxList, stateEntry));

		JButton namesButton = new JButton("Show cube names");
		namesButton.setName(namesName);
		namesButton.setToolTipText("Show cube names from this blockstate's selected model");
		namesButton.addActionListener(event -> showCubeNames(editor, stateEntry));

		insertBeside(addButton, new Component[] { generateButton, resetButton, namesButton });
	}

	private void generate(Object editor, Object boundingBoxList) {
		try {
			Path modelFile = getSelectedModel(editor);
			if (modelFile == null) {
				showError(editor, "No GeckoLib model is selected or the selected model file could not be found.");
				return;
			}
			List<String> boxNames = new ArrayList<>();
			List<double[]> raycastBoxes = new ArrayList<>();
			List<Object> entries = readBoxes(modelFile, editor.getClass().getClassLoader(), boxNames, raycastBoxes);
			Method setEntries = boundingBoxList.getClass().getMethod("setEntries", List.class);
			setEntries.invoke(boundingBoxList, entries);
			editor.getClass().getMethod("updateParametersBasedOnBoundingBoxSize").invoke(editor);
			String registryId = getRegistryId(editor, modelFile);
			if (readRaycastSettings(getRaycastSettingsFile(modelFile)).contains(registryId))
				writeAllRaycastBoxes(editor, modelFile, registryId);
			JOptionPane.showMessageDialog(editor instanceof Component component ? component : null,
					"Generated " + entries.size() + " bounding boxes.\nUse Show cube names to view their names.\nStatic bone rotations are applied; animations are not applied.",
					"Bounding boxes generated", JOptionPane.INFORMATION_MESSAGE);
		} catch (IOException | ReflectiveOperationException | RuntimeException | NoClassDefFoundError e) {
			LOGGER.log(Level.SEVERE, "Could not generate bounding boxes from the selected geometry", e);
			showError(editor, "Could not generate bounding boxes: " + e.getMessage());
		}
	}

	private void generateForState(Object editor, Object stateEntry, Object boundingBoxList) {
		try {
			Path modelFile = getSelectedModel(editor, stateEntry);
			if (modelFile == null) {
				showError(editor, "Select a GeckoLib model for this blockstate before generating boxes.");
				return;
			}

			List<String> boxNames = new ArrayList<>();
			List<double[]> raycastBoxes = new ArrayList<>();
			List<Object> entries = readBoxes(modelFile, editor.getClass().getClassLoader(), boxNames, raycastBoxes);
			boundingBoxList.getClass().getMethod("setEntries", List.class).invoke(boundingBoxList, entries);
			String registryId = getRegistryId(editor, modelFile);
			if (readRaycastSettings(getRaycastSettingsFile(modelFile)).contains(registryId))
				writeAllRaycastBoxes(editor, modelFile, registryId);
			JOptionPane.showMessageDialog(editor instanceof Component component ? component : null,
					"Generated " + entries.size() + " bounding boxes for this blockstate.",
					"Blockstate bounding boxes generated", JOptionPane.INFORMATION_MESSAGE);
		} catch (IOException | ReflectiveOperationException | RuntimeException | NoClassDefFoundError e) {
			LOGGER.log(Level.SEVERE, "Could not generate blockstate bounding boxes from the selected geometry", e);
			showError(editor, "Could not generate blockstate bounding boxes: " + e.getMessage());
		}
	}

	private void showCubeNames(Object editor) {
		showCubeNames(editor, editor);
	}

	private void showCubeNames(Object editor, Object modelOwner) {
		try {
			Path modelFile = getSelectedModel(editor, modelOwner);
			if (modelFile == null) {
				showError(editor, "Select a GeckoLib model before viewing cube names.");
				return;
			}
			List<String> boxNames = new ArrayList<>();
			readBoxes(modelFile, editor.getClass().getClassLoader(), boxNames, new ArrayList<>());
			StringBuilder text = new StringBuilder();
			for (int index = 0; index < boxNames.size(); index++)
				text.append("Box ").append(index + 1).append(": ").append(boxNames.get(index)).append('\n');
			JTextArea names = new JTextArea(text.toString(), Math.min(boxNames.size(), 18), 42);
			names.setEditable(false);
			names.setCaretPosition(0);
			JOptionPane.showMessageDialog(editor instanceof Component component ? component : null,
					new JScrollPane(names), "Bounding box names", JOptionPane.INFORMATION_MESSAGE);
		} catch (IOException | ReflectiveOperationException | RuntimeException | NoClassDefFoundError e) {
			LOGGER.log(Level.SEVERE, "Could not read cube names from the selected geometry", e);
			showError(editor, "Could not read cube names: " + e.getMessage());
		}
	}

	private void updateRaycastSetting(Object editor, JCheckBox checkBox) {
		try {
			Path modelFile = getSelectedModel(editor);
			if (modelFile == null)
				throw new IllegalStateException("Select a GeckoLib model before configuring the raycast shape");
			String registryId = getRegistryId(editor, modelFile);
			Path settingsFile = getRaycastSettingsFile(modelFile);
			Set<String> enabledBlocks = readRaycastSettings(settingsFile);
			if (checkBox.isSelected()) {
				writeAllRaycastBoxes(editor, modelFile, registryId);
				enabledBlocks.add(registryId);
			} else {
				enabledBlocks.remove(registryId);
			}
			writeRaycastSettings(settingsFile, enabledBlocks);
			if (!checkBox.isSelected())
				Files.deleteIfExists(getRaycastBoxesFile(modelFile, registryId));
		} catch (IOException | ReflectiveOperationException | RuntimeException e) {
			LOGGER.log(Level.SEVERE, "Could not save the bounding-box raycast setting", e);
			showError(editor, "Could not save the raycast setting: " + e.getMessage());
			checkBox.setSelected(!checkBox.isSelected());
		}
	}

	private void bindModelSelection(Object editor, JCheckBox checkBox) throws ReflectiveOperationException {
		Field modelField = findField(editor.getClass(), "geoModel");
		modelField.setAccessible(true);
		Object modelCombo = modelField.get(editor);
		if (!(modelCombo instanceof javax.swing.JComboBox<?> comboBox))
			return;
		Object oldListener = comboBox.getClientProperty(MODEL_SELECTION_LISTENER_PROPERTY);
		if (oldListener instanceof java.awt.event.ItemListener listener)
			comboBox.removeItemListener(listener);
		java.awt.event.ItemListener listener = event -> {
			if (event.getStateChange() == java.awt.event.ItemEvent.SELECTED)
				refreshRaycastCheckbox(editor, checkBox);
		};
		comboBox.addItemListener(listener);
		comboBox.putClientProperty(MODEL_SELECTION_LISTENER_PROPERTY, listener);
	}

	private void refreshRaycastCheckbox(Object editor, JCheckBox checkBox) {
		try {
			Path modelFile = getSelectedModel(editor);
			checkBox.setEnabled(modelFile != null);
			if (modelFile != null)
				checkBox.setSelected(isRaycastEnabled(editor, modelFile, getRegistryId(editor, modelFile)));
			else
				checkBox.setSelected(false);
		} catch (IOException | ReflectiveOperationException | RuntimeException e) {
			LOGGER.log(Level.SEVERE, "Could not refresh the bounding-box raycast setting", e);
			showError(editor, "Could not refresh the raycast setting: " + e.getMessage());
			checkBox.setEnabled(false);
			checkBox.setSelected(false);
		}
	}

	private boolean isRaycastEnabled(Object editor, Path modelFile, String registryId)
			throws IOException, ReflectiveOperationException {
		if (!readRaycastSettings(getRaycastSettingsFile(modelFile)).contains(registryId))
			return false;
		writeAllRaycastBoxes(editor, modelFile, registryId);
		return true;
	}

	private void writeAllRaycastBoxes(Object editor, Path modelFile, String registryId)
			throws IOException, ReflectiveOperationException {
		Map<Integer, List<double[]>> raycastBoxesByState = new TreeMap<>();
		Path defaultModel = getSelectedModel(editor);
		if (defaultModel == null)
			throw new IllegalStateException("Select the default GeckoLib model before configuring state raycasts");
		List<double[]> defaultBoxes = new ArrayList<>();
		readBoxes(defaultModel, editor.getClass().getClassLoader(), new ArrayList<>(), defaultBoxes);
		raycastBoxesByState.put(0, defaultBoxes);

		Field stateListField = findField(editor.getClass(), "blockstateList");
		stateListField.setAccessible(true);
		Object stateList = stateListField.get(editor);
		if (stateList != null) {
			@SuppressWarnings("unchecked")
			List<Object> stateEntries = (List<Object>) stateList.getClass().getMethod("getEntries").invoke(stateList);
			for (int index = 0; index < stateEntries.size(); index++) {
				Object stateEntry = stateEntries.get(index);
				Field modelNameField = findField(stateEntry.getClass(), "customModelName");
				modelNameField.setAccessible(true);
				Object modelNameValue = modelNameField.get(stateEntry);
				String modelName = modelNameValue == null ? "" : modelNameValue.toString().trim();
				if (modelName.isEmpty())
					throw new IllegalStateException("Blockstate " + (index + 1) + " has no selected GeckoLib model");
				Path stateModel = findModelFile(editor, modelName);
				if (stateModel == null)
					throw new IllegalStateException("Could not find the model '" + modelName + "' for blockstate " + (index + 1));
				List<double[]> stateBoxes = new ArrayList<>();
				readBoxes(stateModel, editor.getClass().getClassLoader(), new ArrayList<>(), stateBoxes);
				raycastBoxesByState.put(index + 1, stateBoxes);
			}
		}
		writeRaycastBoxes(modelFile, registryId, raycastBoxesByState);
	}

	private String getRegistryId(Object editor, Path modelFile) throws ReflectiveOperationException {
		Object element = editor.getClass().getMethod("getElementFromGUI").invoke(editor);
		Object modElement = element.getClass().getMethod("getModElement").invoke(element);
		String registryName = modElement.getClass().getMethod("getRegistryName").invoke(modElement).toString();
		int namespaceSeparator = registryName.indexOf(':');
		if (namespaceSeparator >= 0)
			registryName = registryName.substring(namespaceSeparator + 1);
		if (registryName.isBlank())
			throw new IllegalStateException("The animated block has no registry name");
		return getModNamespace(modelFile) + ":" + registryName;
	}

	private String getModNamespace(Path modelFile) {
		Path child = modelFile.toAbsolutePath().normalize();
		while (child.getParent() != null) {
			Path parent = child.getParent();
			if (parent.getFileName() != null && parent.getFileName().toString().equalsIgnoreCase("assets"))
				return child.getFileName().toString();
			child = parent;
		}
		throw new IllegalStateException("Could not determine the mod namespace from the selected model path");
	}

	private Path getRaycastSettingsFile(Path modelFile) {
		Path resources = modelFile.toAbsolutePath().normalize();
		while (resources != null && (resources.getFileName() == null
				|| !resources.getFileName().toString().equalsIgnoreCase("resources")))
			resources = resources.getParent();
		if (resources == null || resources.getParent() == null
				|| !resources.getParent().getFileName().toString().equalsIgnoreCase("main")
				|| resources.getParent().getParent() == null
				|| !resources.getParent().getParent().getFileName().toString().equalsIgnoreCase("src"))
			throw new IllegalStateException("The selected model must be inside the workspace src/main/resources folder");
		return resources.resolve("assets").resolve(getModNamespace(modelFile)).resolve(RAYCAST_SETTINGS_PATH);
	}

	private Path getRaycastBoxesFile(Path modelFile, String registryId) {
		int separator = registryId.indexOf(':');
		if (separator < 0 || separator == registryId.length() - 1)
			throw new IllegalArgumentException("Invalid block registry ID: " + registryId);
		return getRaycastSettingsFile(modelFile).getParent().resolve("shapes")
				.resolve(registryId.substring(separator + 1) + ".txt");
	}

	private void writeRaycastBoxes(Path modelFile, String registryId,
			Map<Integer, List<double[]>> raycastBoxesByState) throws IOException {
		if (raycastBoxesByState.isEmpty())
			throw new IllegalArgumentException("No blockstate geometry was generated for the raycast shape");
		Path boxesFile = getRaycastBoxesFile(modelFile, registryId);
		Files.createDirectories(boxesFile.getParent());
		Path temporaryFile = Files.createTempFile(boxesFile.getParent(), "shape-", ".tmp");
		try {
			List<String> lines = new ArrayList<>();
			for (Map.Entry<Integer, List<double[]>> stateEntry : raycastBoxesByState.entrySet()) {
				if (stateEntry.getKey() < 0)
					throw new IllegalArgumentException("Invalid blockstate index in raycast geometry");
				for (double[] box : stateEntry.getValue()) {
					if (box.length != 15)
						throw new IllegalArgumentException("Invalid oriented cube geometry");
					StringBuilder line = new StringBuilder().append(stateEntry.getKey());
					for (double value : box) {
						if (!Double.isFinite(value))
							throw new IllegalArgumentException("A raycast cube contains a non-finite value");
						line.append(' ').append(Double.toString(value));
					}
					lines.add(line.toString());
				}
			}
			if (lines.isEmpty())
				throw new IllegalArgumentException("No cube geometry was generated for the raycast shape");
			Files.write(temporaryFile, lines, StandardCharsets.UTF_8);
			try {
				Files.move(temporaryFile, boxesFile, StandardCopyOption.ATOMIC_MOVE,
						StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temporaryFile, boxesFile, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporaryFile);
		}
	}

	private Set<String> readRaycastSettings(Path settingsFile) throws IOException {
		Set<String> enabledBlocks = new TreeSet<>();
		if (Files.exists(settingsFile)) {
			for (String line : Files.readAllLines(settingsFile, StandardCharsets.UTF_8)) {
				String registryPath = line.trim();
				if (!registryPath.isEmpty())
					enabledBlocks.add(registryPath);
			}
		}
		return enabledBlocks;
	}

	private void writeRaycastSettings(Path settingsFile, Set<String> enabledBlocks) throws IOException {
		if (enabledBlocks.isEmpty()) {
			Files.deleteIfExists(settingsFile);
			return;
		}
		Files.createDirectories(settingsFile.getParent());
		Path temporaryFile = Files.createTempFile(settingsFile.getParent(), "raycast-", ".tmp");
		try {
			Files.write(temporaryFile, enabledBlocks, StandardCharsets.UTF_8);
			try {
				Files.move(temporaryFile, settingsFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temporaryFile, settingsFile, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporaryFile);
		}
	}

	private void reset(Object editor, Object boundingBoxList) {
		reset(editor, boundingBoxList, null);
	}

	private void reset(Object editor, Object boundingBoxList, Object stateEntry) {
		try {
			Class<?> boxType = boundingBoxList.getClass().getClassLoader().loadClass("net.mcreator.element.types.interfaces.IBlockWithBoundingBox$BoxEntry");
			Constructor<?> constructor = boxType.getDeclaredConstructor();
			constructor.setAccessible(true);
			Object entry = constructor.newInstance();
			setNumber(entry, new String[] { "mx", "minX" }, 0);
			setNumber(entry, new String[] { "my", "minY" }, 0);
			setNumber(entry, new String[] { "mz", "minZ" }, 0);
			setNumber(entry, new String[] { "Mx", "maxX" }, 16);
			setNumber(entry, new String[] { "My", "maxY" }, 16);
			setNumber(entry, new String[] { "Mz", "maxZ" }, 16);
			setBoolean(entry, "subtract", false);
			Method setEntries = boundingBoxList.getClass().getMethod("setEntries", List.class);
			setEntries.invoke(boundingBoxList, List.of(entry));
			if (stateEntry == null)
				editor.getClass().getMethod("updateParametersBasedOnBoundingBoxSize").invoke(editor);
		} catch (ReflectiveOperationException | RuntimeException e) {
			LOGGER.log(Level.SEVERE, "Could not reset the bounding boxes", e);
			showError(editor, "Could not reset the bounding boxes: " + e.getMessage());
		}
	}

	private Path getSelectedModel(Object editor) throws ReflectiveOperationException {
		return getSelectedModel(editor, editor);
	}

	private Path getSelectedModel(Object editor, Object modelOwner) throws ReflectiveOperationException {
		Field modelField = findField(modelOwner.getClass(), "geoModel");
		modelField.setAccessible(true);
		Object combo = modelField.get(modelOwner);
		if (!(combo instanceof javax.swing.JComboBox<?> comboBox))
			return null;
		Object selected = comboBox.getSelectedItem();
		if (selected == null)
			return null;
		String modelName = selected.toString().trim();
		if (modelName.isEmpty())
			return null;
		return findModelFile(editor, modelName);
	}

	private Path findModelFile(Object editor, String modelName) throws ReflectiveOperationException {
		Field mcreatorField = findField(editor.getClass(), "mcreator");
		mcreatorField.setAccessible(true);
		Object mcreator = mcreatorField.get(editor);
		Class<?> actionsType = editor.getClass().getClassLoader().loadClass("net.nerdypuzzle.geckolib.parts.PluginModelActions");
		Class<?> mcreatorType = mcreatorField.getType();
		Method getGeomodels = actionsType.getMethod("getGeomodels", mcreatorType);
		@SuppressWarnings("unchecked")
		List<?> models = (List<?>) getGeomodels.invoke(null, mcreator);
		List<String> availableNames = new ArrayList<>();
		for (Object model : models) {
			if (model == null)
				continue;
			if (!(model instanceof File file))
				continue;
			Path path = file.toPath();
			String name = file.getName();
			String absolutePath = file.getAbsolutePath().replace('\\', '/');
			availableNames.add(name);
			String normalizedName = modelName.replace('\\', '/');
			if (name.equals(modelName)
					|| name.replace(".geo.json", "").equals(modelName)
					|| name.replace(".geo.json", "").equals(modelName.replace(".geo.json", ""))
					|| absolutePath.endsWith("/" + normalizedName)
					|| normalizedName.endsWith("/" + name))
				return path;
		}
		LOGGER.warning("Selected GeckoLib model '" + modelName + "' was not found among: " + String.join(", ", availableNames));
		return null;
	}

	private List<Object> readBoxes(Path file, ClassLoader boxClassLoader, List<String> boxNames,
			List<double[]> raycastBoxes)
			throws IOException, ReflectiveOperationException, JsonParseException {
		JsonObject root;
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			root = JsonParser.parseReader(reader).getAsJsonObject();
		}

		JsonElement geometriesElement = root.get("minecraft:geometry");
		if (geometriesElement == null || !geometriesElement.isJsonArray())
			throw new IllegalArgumentException("The selected file has no minecraft:geometry array");

		Class<?> boxType = boxClassLoader.loadClass("net.mcreator.element.types.interfaces.IBlockWithBoundingBox$BoxEntry");
		Constructor<?> constructor = boxType.getDeclaredConstructor();
		constructor.setAccessible(true);
		List<Object> entries = new ArrayList<>();
		Map<String, JsonObject> bonesByName = new HashMap<>();

		for (JsonElement geometryElement : geometriesElement.getAsJsonArray()) {
			JsonObject geometry = geometryElement.getAsJsonObject();
			JsonArray bones = geometry.has("bones") ? geometry.getAsJsonArray("bones") : new JsonArray();
			for (JsonElement boneElement : bones) {
				JsonObject bone = boneElement.getAsJsonObject();
				JsonElement nameElement = bone.get("name");
				if (nameElement != null)
					bonesByName.put(nameElement.getAsString(), bone);
			}
		}
		
		Map<String, Matrix> boneMatrices = new HashMap<>();
		for (JsonElement geometryElement : geometriesElement.getAsJsonArray()) {
			JsonObject geometry = geometryElement.getAsJsonObject();
			JsonArray bones = geometry.has("bones") ? geometry.getAsJsonArray("bones") : new JsonArray();
			for (JsonElement boneElement : bones) {
				JsonObject bone = boneElement.getAsJsonObject();
				processBone(bone, bonesByName, boneMatrices, constructor, entries, boxNames, raycastBoxes);
			}
		}

		if (entries.isEmpty())
			throw new IllegalArgumentException("No cubes were found in the selected geometry");
		return entries;
	}

	private void processBone(JsonObject bone, Map<String, JsonObject> bonesByName,
			Map<String, Matrix> boneMatrices, Constructor<?> constructor, List<Object> entries, List<String> boxNames,
			List<double[]> raycastBoxes)
			throws ReflectiveOperationException {
		String name = bone.has("name") ? bone.get("name").getAsString() : null;
		if (name != null && boneMatrices.containsKey(name))
			return;

		Matrix parentMatrix = Matrix.identity();
		if (bone.has("parent")) {
			String parentName = bone.get("parent").getAsString();
			JsonObject parent = bonesByName.get(parentName);
			if (parent != null)
				processBone(parent, bonesByName, boneMatrices, constructor, entries, boxNames, raycastBoxes);
			Matrix knownParent = boneMatrices.get(parentName);
			if (knownParent != null)
				parentMatrix = knownParent;
		}

		double[] pivot = modelPosition(bone.has("pivot") ? vector(bone, "pivot") : new double[] { 0, 0, 0 });
		double[] rotation = modelRotation(bone.has("rotation") ? vector(bone, "rotation") : new double[] { 0, 0, 0 });
		Matrix boneMatrix = parentMatrix.multiply(Matrix.rotateAroundPivot(pivot, rotation));
		if (name != null)
			boneMatrices.put(name, boneMatrix);

		JsonArray cubes = bone.has("cubes") ? bone.getAsJsonArray("cubes") : new JsonArray();
		int cubeIndex = 0;
		for (JsonElement cubeElement : cubes) {
			cubeIndex++;
			JsonObject cube = cubeElement.getAsJsonObject();
			String cubeName = cube.has("name") ? cube.get("name").getAsString().trim() : "";
			if (cubeName.isEmpty())
				cubeName = (name == null || name.isBlank() ? "cube" : name) + " cube " + cubeIndex;
			double[] origin = vector(cube, "origin");
			double[] size = vector(cube, "size");
			double inflate = cube.has("inflate") ? cube.get("inflate").getAsDouble() : 0;
			if (!Double.isFinite(inflate))
				throw new IllegalArgumentException("A cube has a non-finite inflate value");
			Matrix cubeMatrix = boneMatrix;
			if (cube.has("rotation")) {
				double[] cubePivot = cube.has("pivot") ? vector(cube, "pivot")
						: new double[] { origin[0] + size[0] / 2, origin[1] + size[1] / 2, origin[2] + size[2] / 2 };
				cubeMatrix = boneMatrix.multiply(Matrix.rotateAroundPivot(modelPosition(cubePivot), modelRotation(vector(cube, "rotation"))));
			}
			double halfX = size[0] / 2 + inflate;
			double halfY = size[1] / 2 + inflate;
			double halfZ = size[2] / 2 + inflate;
			if (halfX < 0 || halfY < 0 || halfZ < 0)
				throw new IllegalArgumentException("A cube's inflate value makes its dimensions negative");
			double[] center = cubeMatrix.transform(modelPosition(new double[] {
					origin[0] + size[0] / 2, origin[1] + size[1] / 2, origin[2] + size[2] / 2
			}));
			double[] axisX = cubeMatrix.transformDirection(new double[] { 1, 0, 0 });
			double[] axisY = cubeMatrix.transformDirection(new double[] { 0, 1, 0 });
			double[] axisZ = cubeMatrix.transformDirection(new double[] { 0, 0, 1 });
			raycastBoxes.add(new double[] {
					(center[0] + 8) / 16, center[1] / 16, (center[2] + 8) / 16,
					axisX[0], axisX[1], axisX[2], axisY[0], axisY[1], axisY[2], axisZ[0], axisZ[1], axisZ[2],
					halfX / 16, halfY / 16, halfZ / 16
			});

			double[][] corners = {
				{ origin[0] - inflate, origin[1] - inflate, origin[2] - inflate },
				{ origin[0] + size[0] + inflate, origin[1] - inflate, origin[2] - inflate },
				{ origin[0] - inflate, origin[1] + size[1] + inflate, origin[2] - inflate },
				{ origin[0] - inflate, origin[1] - inflate, origin[2] + size[2] + inflate },
				{ origin[0] + size[0] + inflate, origin[1] + size[1] + inflate, origin[2] - inflate },
				{ origin[0] - inflate, origin[1] + size[1] + inflate, origin[2] + size[2] + inflate },
				{ origin[0] + size[0] + inflate, origin[1] - inflate, origin[2] + size[2] + inflate },
				{ origin[0] + size[0] + inflate, origin[1] + size[1] + inflate, origin[2] + size[2] + inflate }
			};

			double minX = Double.POSITIVE_INFINITY;
			double minY = Double.POSITIVE_INFINITY;
			double minZ = Double.POSITIVE_INFINITY;
			double maxX = Double.NEGATIVE_INFINITY;
			double maxY = Double.NEGATIVE_INFINITY;
			double maxZ = Double.NEGATIVE_INFINITY;
			for (double[] corner : corners) {
				double[] transformed = cubeMatrix.transform(modelPosition(corner));
				minX = Math.min(minX, transformed[0]);
				minY = Math.min(minY, transformed[1]);
				minZ = Math.min(minZ, transformed[2]);
				maxX = Math.max(maxX, transformed[0]);
				maxY = Math.max(maxY, transformed[1]);
				maxZ = Math.max(maxZ, transformed[2]);
			}

			Object entry = constructor.newInstance();
			setNumber(entry, new String[] { "mx", "minX" }, minX + 8);
			setNumber(entry, new String[] { "my", "minY" }, minY);
			setNumber(entry, new String[] { "mz", "minZ" }, minZ + 8);
			setNumber(entry, new String[] { "Mx", "maxX" }, maxX + 8);
			setNumber(entry, new String[] { "My", "maxY" }, maxY);
			setNumber(entry, new String[] { "Mz", "maxZ" }, maxZ + 8);
			setBoolean(entry, "subtract", false);
			entries.add(entry);
			boxNames.add(cubeName);
		}
	}

	private double[] vector(JsonObject object, String name) {
		JsonElement value = object.get(name);
		if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() != 3)
			throw new IllegalArgumentException("A cube is missing a valid " + name + " vector");
		JsonArray array = value.getAsJsonArray();
		double[] result = { array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble() };
		for (double coordinate : result) {
			if (!Double.isFinite(coordinate))
				throw new IllegalArgumentException("A cube has a non-finite " + name + " coordinate");
		}
		return result;
	}

	private double[] modelPosition(double[] position) {
		return new double[] { -position[0], position[1], position[2] };
	}

	private double[] modelRotation(double[] rotation) {
		return new double[] { -rotation[0], -rotation[1], rotation[2] };
	}

	private void setNumber(Object entry, String[] names, double value) throws ReflectiveOperationException {
		Field field = findAnyField(entry.getClass(), names);
		field.setAccessible(true);
		if (field.getType() == float.class || field.getType() == Float.class)
			field.set(entry, (float) value);
		else
			field.set(entry, value);
	}

	private void setBoolean(Object entry, String name, boolean value) throws ReflectiveOperationException {
		Field field = findField(entry.getClass(), name);
		field.setAccessible(true);
		field.setBoolean(entry, value);
	}

	private Field findAnyField(Class<?> type, String[] names) throws NoSuchFieldException {
		for (String name : names) {
			try {
				return findField(type, name);
			} catch (NoSuchFieldException ignored) {
				// Try the next known field name.
			}
		}
		throw new NoSuchFieldException(String.join("/", names));
	}

	private Field findField(Class<?> type, String name) throws NoSuchFieldException {
		for (Class<?> current = type; current != null; current = current.getSuperclass()) {
			try {
				return current.getDeclaredField(name);
			} catch (NoSuchFieldException ignored) {
				// Continue through the class hierarchy.
			}
		}
		throw new NoSuchFieldException(name);
	}

	private JButton findAddButton(Container container) {
		for (Component child : container.getComponents()) {
			if (child instanceof JButton button && button.getText() != null
					&& button.getText().toLowerCase().contains("add bounding box"))
				return button;
			if (child instanceof Container nested) {
				JButton found = findAddButton(nested);
				if (found != null)
					return found;
			}
		}
		return null;
	}

	private boolean containsButton(Container container) {
		for (Component child : container.getComponents()) {
			if (child instanceof JButton button
					&& (BUTTON_NAME.equals(button.getName()) || RESET_BUTTON_NAME.equals(button.getName())))
				return true;
			if (child instanceof Container nested && containsButton(nested))
				return true;
		}
		return false;
	}

	private boolean hasButton(Container container, String name) {
		return findButton(container, name) != null;
	}

	private JButton findButton(Container container, String name) {
		for (Component child : container.getComponents()) {
			if (child instanceof JButton button && name.equals(button.getName()))
				return button;
			if (child instanceof Container nested) {
				JButton found = findButton(nested, name);
				if (found != null)
					return found;
			}
		}
		return null;
	}

	private JCheckBox findCheckBox(Container container, String name) {
		for (Component child : container.getComponents()) {
			if (child instanceof JCheckBox checkBox && name.equals(checkBox.getName()))
				return checkBox;
			if (child instanceof Container nested) {
				JCheckBox found = findCheckBox(nested, name);
				if (found != null)
					return found;
			}
		}
		return null;
	}

	private void insertBeside(JButton addButton, JButton generateButton, JButton resetButton,
			JButton namesButton, JCheckBox raycastCheckBox) {
		insertBeside(addButton, new Component[] { generateButton, resetButton, namesButton, raycastCheckBox });
	}

	private void insertBeside(JButton addButton, Component[] controls) {
		Container parent = addButton.getParent();
		if (parent.getLayout() instanceof BorderLayout borderLayout) {
			Object constraint = borderLayout.getConstraints(addButton);
			parent.remove(addButton);
			JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
			buttons.setOpaque(false);
			buttons.add(addButton);
			for (Component control : controls)
				buttons.add(control);
			parent.add(buttons, constraint);
		} else if (parent.getLayout() instanceof GridBagLayout gridBagLayout) {
			GridBagConstraints constraints = (GridBagConstraints) gridBagLayout.getConstraints(addButton).clone();
			int gridX = constraints.gridx < 0 ? 1 : constraints.gridx + 1;
			for (Component control : controls) {
				if (control.getParent() == null) {
					GridBagConstraints controlConstraints = (GridBagConstraints) constraints.clone();
					controlConstraints.gridx = gridX;
					parent.add(control, controlConstraints);
				}
				gridX++;
			}
		} else {
			int index = parent.getComponentZOrder(addButton);
			for (Component control : controls) {
				if (control.getParent() == null)
					parent.add(control, ++index);
			}
		}
		parent.revalidate();
		parent.repaint();
	}

	private static final class Matrix {
		private final double[][] values;

		private Matrix(double[][] values) {
			this.values = values;
		}

		private static Matrix identity() {
			return new Matrix(new double[][] {
				{ 1, 0, 0, 0 },
				{ 0, 1, 0, 0 },
				{ 0, 0, 1, 0 },
				{ 0, 0, 0, 1 }
			});
		}

		private static Matrix translation(double x, double y, double z) {
			return new Matrix(new double[][] {
				{ 1, 0, 0, x },
				{ 0, 1, 0, y },
				{ 0, 0, 1, z },
				{ 0, 0, 0, 1 }
			});
		}

		private static Matrix rotateX(double degrees) {
			double radians = Math.toRadians(degrees);
			double cosine = Math.cos(radians);
			double sine = Math.sin(radians);
			return new Matrix(new double[][] {
				{ 1, 0, 0, 0 },
				{ 0, cosine, -sine, 0 },
				{ 0, sine, cosine, 0 },
				{ 0, 0, 0, 1 }
			});
		}

		private static Matrix rotateY(double degrees) {
			double radians = Math.toRadians(degrees);
			double cosine = Math.cos(radians);
			double sine = Math.sin(radians);
			return new Matrix(new double[][] {
				{ cosine, 0, sine, 0 },
				{ 0, 1, 0, 0 },
				{ -sine, 0, cosine, 0 },
				{ 0, 0, 0, 1 }
			});
		}

		private static Matrix rotateZ(double degrees) {
			double radians = Math.toRadians(degrees);
			double cosine = Math.cos(radians);
			double sine = Math.sin(radians);
			return new Matrix(new double[][] {
				{ cosine, -sine, 0, 0 },
				{ sine, cosine, 0, 0 },
				{ 0, 0, 1, 0 },
				{ 0, 0, 0, 1 }
			});
		}

		private static Matrix rotateAroundPivot(double[] pivot, double[] rotation) {
			return translation(pivot[0], pivot[1], pivot[2])
					.multiply(rotateZ(rotation[2]))
					.multiply(rotateY(rotation[1]))
					.multiply(rotateX(rotation[0]))
					.multiply(translation(-pivot[0], -pivot[1], -pivot[2]));
		}

		private Matrix multiply(Matrix right) {
			double[][] result = new double[4][4];
			for (int row = 0; row < 4; row++) {
				for (int column = 0; column < 4; column++) {
					for (int inner = 0; inner < 4; inner++)
						result[row][column] += values[row][inner] * right.values[inner][column];
				}
			}
			return new Matrix(result);
		}

		private double[] transform(double[] point) {
			double x = point[0];
			double y = point[1];
			double z = point[2];
			return new double[] {
				values[0][0] * x + values[0][1] * y + values[0][2] * z + values[0][3],
				values[1][0] * x + values[1][1] * y + values[1][2] * z + values[1][3],
				values[2][0] * x + values[2][1] * y + values[2][2] * z + values[2][3]
			};
		}

		private double[] transformDirection(double[] direction) {
			double x = direction[0];
			double y = direction[1];
			double z = direction[2];
			return new double[] {
				values[0][0] * x + values[0][1] * y + values[0][2] * z,
				values[1][0] * x + values[1][1] * y + values[1][2] * z,
				values[2][0] * x + values[2][1] * y + values[2][2] * z
			};
		}
	}

	private void showError(Object parent, String message) {
		JOptionPane.showMessageDialog(parent instanceof Component component ? component : null,
				message, "Bounding box generator", JOptionPane.ERROR_MESSAGE);
	}
}
