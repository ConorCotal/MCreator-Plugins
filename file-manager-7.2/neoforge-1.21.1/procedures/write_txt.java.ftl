<#assign fmVar = field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")>
<#assign fmId = field$VAR?replace("local:", "")?replace("global:", "global_")>
try (BufferedWriter _fm_${fmId}_bw = new BufferedWriter(new FileWriter(${fmVar}, java.nio.charset.StandardCharsets.UTF_8, ${input$appendMode}))) {
	${statement$text}
} catch (IOException e) {
	${JavaModName}.LOGGER.error("Failed to write file " + ${fmVar}, e);
}