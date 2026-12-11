<#include "mcitems_json.ftl">
<#t>
<#function isExternalRegistryElement mappedElement>
    <#local elementName = mappedElement?keep_after("CUSTOM:")>
    <#local element = generator.getWorkspace().getModElementByName(elementName)>
    <#return element?? && element.getType().getRegistryName() == "externalregistryitem">
</#function>

<#function externalRegistryTypeForId registryName>
    <#list generator.getWorkspace().getModElements() as element>
        <#if element.getType().getRegistryName() == "externalregistryitem">
            <#local externalItem = element.getGeneratableElement()>
            <#if externalItem?? && externalItem.getRegistryName() == registryName>
                <#return externalItem.getEntryType()>
            </#if>
        </#if>
    </#list>
    <#return "item">
</#function>

<#function externalRegistryReferenceForId registryName>
    <#local registryType = externalRegistryTypeForId(registryName)>
    <#local registry = (registryType == "block")?then("BLOCKS", "ITEMS")>
    <#local namespace = registryName?keep_before(":")>
    <#local path = registryName?keep_after(":")>
    <#return "net.minecraftforge.registries.ForgeRegistries." + registry
        + ".getValue(new net.minecraft.resources.ResourceLocation(\"" + namespace + "\", \"" + path + "\"))">
</#function>

<#function externalRegistryReference mappedElement>
    <#local elementName = mappedElement?keep_after("CUSTOM:")>
    <#local element = generator.getWorkspace().getModElementByName(elementName)>
    <#local externalItem = element.getGeneratableElement()>
    <#return externalRegistryReferenceForId(externalItem.getRegistryName())>
</#function>

<#function externalRegistryId mappedBlock>
    <#if mappedBlock?is_string>
        <#if mappedBlock?starts_with("EXTERNAL:")>
            <#return mappedBlock?substring(9)>
        </#if>
    <#else>
        <#local unmappedValue = mappedBlock.getUnmappedValue()>
        <#if unmappedValue?starts_with("EXTERNAL:")>
            <#return unmappedValue?substring(9)>
        </#if>
    </#if>
    <#return "">
</#function>

<#function mappedBlockToBlockStateCode mappedBlock>
    <#if mappedBlock?trim?starts_with("/*@BlockState*/")>
        <#return mappedBlock?replace("/*@BlockState*/","")>
    <#elseif mappedBlock?contains("/*@?*/")>
        <#assign outputs = mappedBlock?keep_after("/*@?*/")?keep_before_last(")")>
        <#return mappedBlock?keep_before("/*@?*/") + "?" + mappedBlockToBlockStateCode(outputs?keep_before("/*@:*/"))
            + ":" + mappedBlockToBlockStateCode(outputs?keep_after("/*@:*/")) + ")">
    <#else>
        <#return mappedBlockToBlock(mappedBlock) + ".defaultBlockState()">
    </#if>
</#function>

<#function mappedBlockToBlock mappedBlock>
    <#local externalId = externalRegistryId(mappedBlock)>
    <#if externalId?has_content>
        <#return externalRegistryReferenceForId(externalId)>
    <#elseif mappedBlock?trim?starts_with("/*@BlockState*/")>
        <#return mappedBlock?replace("/*@BlockState*/","") + ".getBlock()">
    <#elseif mappedBlock?contains("/*@?*/")>
        <#assign outputs = mappedBlock?keep_after("/*@?*/")?keep_before_last(")")>
        <#return mappedBlock?keep_before("/*@?*/") + "?" + mappedBlockToBlock(outputs?keep_before("/*@:*/"))
            + ":" + mappedBlockToBlock(outputs?keep_after("/*@:*/")) + ")">
    <#elseif mappedBlock?starts_with("CUSTOM:")>
        <#return mappedElementToRegistryEntry(mappedBlock)>
    <#else>
        <#return mappedBlock>
    </#if>
</#function>

<#function mappedMCItemToItemStackCode mappedBlock amount=1>
    <#local externalId = externalRegistryId(mappedBlock)>
    <#if externalId?has_content>
        <#return toItemStack(externalRegistryReferenceForId(externalId), amount)>
    <#elseif mappedBlock?trim?starts_with("/*@ItemStack*/")>
        <#return mappedBlock?replace("/*@ItemStack*/", "")>
    <#elseif mappedBlock?contains("/*@?*/")>
        <#assign outputs = mappedBlock?keep_after("/*@?*/")?keep_before_last(")")>
        <#return mappedBlock?keep_before("/*@?*/") + "?" + mappedMCItemToItemStackCode(outputs?keep_before("/*@:*/"), amount)
            + ":" + mappedMCItemToItemStackCode(outputs?keep_after("/*@:*/"), amount) + ")">
    <#elseif mappedBlock?starts_with("CUSTOM:")>
        <#return toItemStack(mappedElementToRegistryEntry(mappedBlock), amount)>
    <#else>
        <#return toItemStack(mappedBlock, amount)>
    </#if>
</#function>

<#function toItemStack item amount>
    <#if amount == 1>
        <#return "new ItemStack(" + item + ")">
    <#else>
        <#return "new ItemStack(" + item + "," + (amount == amount?floor)?then(amount + ")","(int)(" + amount + "))")>
    </#if>
</#function>

<#function mappedMCItemToItem mappedBlock>
    <#local externalId = externalRegistryId(mappedBlock)>
    <#if externalId?has_content>
        <#local expression = externalRegistryReferenceForId(externalId)>
        <#if externalRegistryTypeForId(externalId) == "block">
            <#return expression + ".asItem()">
        </#if>
        <#return expression>
    <#elseif mappedBlock?trim?starts_with("/*@ItemStack*/")>
        <#return mappedBlock?replace("/*@ItemStack*/", "") + ".getItem()">
    <#elseif mappedBlock?contains("/*@?*/")>
        <#assign outputs = mappedBlock?keep_after("/*@?*/")?keep_before_last(")")>
        <#return mappedBlock?keep_before("/*@?*/") + "?" + mappedMCItemToItem(outputs?keep_before("/*@:*/"))
            + ":" + mappedMCItemToItem(outputs?keep_after("/*@:*/")) + ")">
    <#elseif mappedBlock?starts_with("CUSTOM:")>
        <#return mappedElementToRegistryEntry(mappedBlock) + generator.isBlock(mappedBlock)?then(".asItem()", "")>
    <#else>
        <#return mappedBlock + mappedBlock?contains("Blocks.")?then(".asItem()","")>
    </#if>
</#function>

<#function mappedMCItemToIngredient mappedBlock>
    <#if mappedBlock.getUnmappedValue().starts_with("TAG:")>
        <#return "Ingredient.of(ItemTags.create(new ResourceLocation(\"" + mappedBlock.asTagEntry() + "\")))">
    <#elseif mappedBlock.getMappedValue(1).startsWith("#")>
        <#return "Ingredient.of(ItemTags.create(new ResourceLocation(\"" + mappedBlock.getMappedValue(1).replace("#", "") + "\")))">
    <#else>
        <#return "Ingredient.of(" + mappedMCItemToItemStackCode(mappedBlock, 1) + ")">
    </#if>
</#function>

<#function mappedMCItemsToIngredient mappedBlocks=[]>
    <#if !mappedBlocks??>
        <#return "Ingredient.EMPTY">
    <#elseif mappedBlocks?size == 1>
        <#return mappedMCItemToIngredient(mappedBlocks?first)>
    <#else>
        <#assign itemsOnly = true>

        <#list mappedBlocks as mappedBlock>
            <#if mappedBlock.getUnmappedValue().starts_with("TAG:") || mappedBlock.getMappedValue(1).startsWith("#")>
                <#assign itemsOnly = false>
                <#break>
            </#if>
        </#list>

        <#if itemsOnly>
            <#assign retval = "Ingredient.of(">
            <#list mappedBlocks as mappedBlock>
                <#assign retval += mappedMCItemToItemStackCode(mappedBlock, 1)>

                <#if mappedBlock?has_next>
                    <#assign retval += ",">
                </#if>
            </#list>
            <#return retval + ")">
        <#else>
            <#assign retval = "CompoundIngredient.of(">
            <#list mappedBlocks as mappedBlock>
                <#assign retval += mappedMCItemToIngredient(mappedBlock)>

                <#if mappedBlock?has_next>
                    <#assign retval += ",">
                </#if>
            </#list>
            <#return retval + ")">
        </#if>
    </#if>
</#function>

<#function containsAnyOfBlocks elements blockToCheck>
    <#assign blocks = []>
    <#assign tags = []>
    <#assign retval = "">

    <#list elements as block>
        <#if block.getUnmappedValue().starts_with("TAG:")>
            <#assign tags += [block.asTagEntry()]>
        <#elseif block.getMappedValue(1).startsWith("#")>
            <#assign tags += [block.getMappedValue(1).replace("#", "")]>
        <#else>
            <#assign blocks += [mappedBlockToBlock(block)]>
        </#if>
    </#list>

    <#if !blocks?has_content && !tags?has_content>
        <#return "false">
    <#elseif blocks?has_content>
    	<#assign retval += "List.of(">
        <#list blocks as block>
        	<#assign retval += block>
			<#if block?has_next><#assign retval += ","></#if>
        </#list>
        <#assign retval += ").contains("+ blockToCheck + ".getBlock())">

        <#if tags?has_content>
        	<#assign retval += "||">
        </#if>
    </#if>

    <#if tags?has_content>
    	<#assign retval += "Stream.of(">
        <#list tags as tag>
        	<#assign retval += "BlockTags.create(new ResourceLocation(\"" + tag + "\"))">
            <#if tag?has_next><#assign retval += ","></#if>
        </#list>
        <#assign retval += ").anyMatch(" + blockToCheck + "::is)">
    </#if>

    <#return retval>
</#function>

<#function mappedElementToRegistryEntry mappedElement>
    <#if isExternalRegistryElement(mappedElement)>
        <#return externalRegistryReference(mappedElement)>
    </#if>
    <#return JavaModName + generator.isBlock(mappedElement)?then("Blocks", "Items") + "."
        + handleExtension(mappedElement, generator.getRegistryNameFromFullName(mappedElement))?upper_case + ".get()">
</#function>
