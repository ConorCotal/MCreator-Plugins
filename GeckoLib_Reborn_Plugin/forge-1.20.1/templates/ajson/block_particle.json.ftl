<#assign particleTexture = data.particleTexture?has_content?then(data.particleTexture, data.texture)>
<#assign particleTextureLocation = particleTexture?contains(":")?then(particleTexture?keep_before(":") + ":block/" + particleTexture?keep_after(":"), modid + ":block/" + particleTexture)>
{
  "parent": "${modid}:displaysettings/${data.displaySettings?replace(".json", "")}",
  "textures": {
    "particle": "${particleTextureLocation}"
  }
}