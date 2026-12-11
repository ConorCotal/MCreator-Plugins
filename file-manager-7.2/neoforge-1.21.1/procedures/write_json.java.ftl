<#assign fmVar = field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")>
try (FileWriter _fmJsonWriter = new FileWriter(${fmVar}, java.nio.charset.StandardCharsets.UTF_8)) {
	_fmJsonWriter.write(new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(${field$JOBJVAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}));
} catch (IOException e) {
	${JavaModName}.LOGGER.error("Failed to write JSON file " + ${fmVar}, e);
}