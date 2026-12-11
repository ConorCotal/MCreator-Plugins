(new Object() {
	public String getWorldName(LevelAccessor _world) {
		net.minecraft.server.MinecraftServer _server = _world instanceof ServerLevel _serverLevel ? _serverLevel.getServer() : ServerLifecycleHooks.getCurrentServer();
		return _server != null ? _server.getWorldData().getLevelName() : "";
	}
}.getWorldName(world))