if (world instanceof ServerLevel _fmServerLevel) {
	String _fmNamespace = ${input$namespace};
	for (net.minecraft.server.packs.resources.Resource _fmResource : _fmServerLevel.getServer().getResourceManager()
			.listResources(${input$directory}, _fmId -> _fmId.getNamespace().equals(_fmNamespace) && _fmId.getPath().endsWith(".json")).values()) {
		com.google.gson.JsonObject jsoniterator;
		try (java.io.BufferedReader _fmReader = new java.io.BufferedReader(new java.io.InputStreamReader(_fmResource.open()))) {
			jsoniterator = com.google.gson.JsonParser.parseReader(_fmReader).getAsJsonObject();
		} catch (Exception e) {
			continue;
		}
		${statement$foreach}
	}
}