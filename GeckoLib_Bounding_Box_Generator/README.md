# GeckoLib Bounding Box Generator

This MCreator 2026.3 add-on adds **Generate bounding boxes** and
**Reset bounding boxes** buttons beside **Add bounding box** in the GeckoLib
animated block editor.

1. Restart MCreator.
2. Open an animated block and select its GeckoLib model.
3. Go to **Bounding boxes**.
4. Click **Generate bounding boxes**. If no model is selected, a message appears and the existing boxes are left unchanged.
5. The current entries are replaced with one collision box per geometry cube.
6. Click **Show cube names** to see the box index mapped to the cube name (or its parent bone name and cube index).
7. In each custom blockstate, use its **Generate bounding boxes** button to create boxes from that state's selected GeckoLib model. The same raycast checkbox applies to the whole block and selects the corresponding geometry for each state.
8. Enable **Use bounding boxes for raycast** to use the exact rotated cubes for block targeting and the visible hit outline. This setting is saved once per animated block and does not change physical collision.
9. Click **Reset bounding boxes** to restore one full `0,0,0` to `16,16,16` box.

The generator applies static bone and cube rotations using GeckoLib's model-space
axis conventions, nested `pivot` transforms, and each cube's `inflate` value.
Bone animations are not applied because generated geometry remains constant for
gameplay.

The common raycast option writes its per-block setting into
`src/main/resources/assets/<modid>/geckolibbbox/raycast-enabled.txt` and the
oriented cube data for blockstate 0 and each custom blockstate into
`geckolibbbox/shapes/<block-registry-name>.txt`. Forge projects with animated
blocks get a Mixin that ray-tests the selected state's oriented cubes and
renders their exact outline. Run the project again after changing the checkbox
so the resources are recopied into the development environment.
Regenerate code after updating the GeckoLib plugin so the new raycast and
outline Mixins are generated into existing workspaces.
