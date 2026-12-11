<#assign fmVar = field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")>
<#assign fmJson = field$JOBJVAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")>
<#assign fmId = field$JOBJVAR?replace("local:", "")?replace("global:", "global_")>
{
	com.google.gson.JsonObject _fm_${fmId}_read = new Object() {
		public com.google.gson.JsonObject read(File _file) {
			try (BufferedReader _reader = new BufferedReader(new FileReader(_file, java.nio.charset.StandardCharsets.UTF_8))) {
				com.google.gson.JsonElement _element = com.google.gson.JsonParser.parseReader(_reader);
				if (_element.isJsonObject())
					return _element.getAsJsonObject();
				if (_element.isJsonNull())
					return new com.google.gson.JsonObject();
				${JavaModName}.LOGGER.error("JSON file " + _file + " does not contain a JSON object");
			} catch (IOException | RuntimeException e) {
				${JavaModName}.LOGGER.error("Failed to read JSON file " + _file, e);
			}
			return null;
		}
	}.read(${fmVar});
	if (_fm_${fmId}_read != null) {
		${fmJson} = _fm_${fmId}_read;
		${statement$values}
	}
}