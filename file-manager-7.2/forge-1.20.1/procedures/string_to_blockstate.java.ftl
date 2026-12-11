/*@BlockState*/new Object() {
	public BlockState getBlockState(String _nbt) {
		try {
			return NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), TagParser.parseTag(_nbt));
		} catch (Exception e) {
			${JavaModName}.LOGGER.error("Failed to parse block state " + _nbt, e);
			return Blocks.AIR.defaultBlockState();
		}
	}
}.getBlockState(${input$string})