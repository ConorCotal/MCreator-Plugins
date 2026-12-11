<#assign fmVar = field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")>
try {
	org.apache.commons.io.FileUtils.moveFile(${fmVar}, new File(${input$toLocation}));
} catch (IOException | IllegalArgumentException e) {
	${JavaModName}.LOGGER.error("Failed to move file " + ${fmVar}, e);
}