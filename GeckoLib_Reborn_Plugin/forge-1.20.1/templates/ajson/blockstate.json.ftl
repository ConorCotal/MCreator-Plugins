{
 "parent": "${modid}:custom/${registryname}_particle"
 <#if data.particleTexture?has_content>,
   <#assign particleTexture = data.particleTexture>
   <#assign particleTextureLocation = particleTexture?contains(":")?then(particleTexture?keep_before(":") + ":block/" + particleTexture?keep_after(":"), modid + ":block/" + particleTexture)>
   "textures": {
     "particle": "${particleTextureLocation}"
   }
 </#if>
}