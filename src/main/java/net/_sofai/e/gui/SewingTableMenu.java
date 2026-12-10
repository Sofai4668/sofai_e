package net._sofai.e.gui;

import net._sofai.e.SofaiSEquipment;
import net._sofai.e.block.ModBlocks;
import net._sofai.e.recipe.ModRecipes;
import net._sofai.e.recipe.SewingTableRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.inventory.Slot.Section;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Objects;

public class SewingTableMenu extends AbstractContainerMenu {
    public static final int INPUT_SLOT = 0;
    public static final int RESULT_SLOT = 1;
    private static final int INV_SLOT_START = 2;
    private static final int INV_SLOT_END = 29;
    private static final int USE_ROW_SLOT_START = 29;
    private static final int USE_ROW_SLOT_END = 38;
    private static final TagKey<Item> SEWABLE_TAG = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(SofaiSEquipment.MOD_ID, "sewable"));
    private final ContainerLevelAccess access;
    private final DataSlot selectedRecipeIndex;
    private final Level level;
    private List<RecipeHolder<SewingTableRecipe>> recipesForInput;
    private ItemStack input;
    private long lastSoundTime;
    private final Slot inputSlot;
    private final Slot resultSlot;
    private Runnable slotUpdateListener;
    public final Container container;
    private final ResultContainer resultContainer;

    public SewingTableMenu(final int containerId, final Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public SewingTableMenu(final int containerId, final Inventory inventory, final ContainerLevelAccess access) {
        super(ModMenuTypes.SEWING_TABLE, containerId);
        this.selectedRecipeIndex = DataSlot.standalone();
        this.recipesForInput = List.of();
        this.input = ItemStack.EMPTY;
        this.slotUpdateListener = () -> {
        };
        this.container = new SimpleContainer(1) {
            {
                Objects.requireNonNull(SewingTableMenu.this);
            }

            public void setChanged() {
                super.setChanged();
                SewingTableMenu.this.slotsChanged(this);
                SewingTableMenu.this.slotUpdateListener.run();
            }
        };
        this.resultContainer = new ResultContainer();
        this.access = access;
        this.level = inventory.player.level();
        this.inputSlot = this.addSlot(new Slot(this.container, 0, 20, 33, Section.INPUT) {
            {
                Objects.requireNonNull(SewingTableMenu.this);
            }

            public boolean mayPlace(final ItemStack itemStack) {
                return itemStack.is(SEWABLE_TAG);
            }
        });
        this.resultSlot = this.addSlot(new Slot(this.resultContainer, 1, 143, 33, Section.RESULT) {
            {
                Objects.requireNonNull(SewingTableMenu.this);
            }

            public boolean mayPlace(final ItemStack itemStack) {
                return false;
            }

            public void onTake(final Player player, final ItemStack carried) {
                carried.onCraftedBy(player, carried.getCount());
                SewingTableMenu.this.resultContainer.awardUsedRecipes(player, this.getRelevantItems());
                ItemStack remaining = SewingTableMenu.this.inputSlot.remove(1);
                if (!remaining.isEmpty()) {
                    SewingTableMenu.this.setupResultSlot(SewingTableMenu.this.selectedRecipeIndex.get());
                }

                access.execute((level, pos) -> {
                    long gameTime = level.getGameTime();
                    if (SewingTableMenu.this.lastSoundTime != gameTime) {
                        level.playSound((Entity)null, pos, SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS);
                        SewingTableMenu.this.lastSoundTime = gameTime;
                    }

                });
                super.onTake(player, carried);
            }

            private List<ItemStack> getRelevantItems() {
                return List.of(SewingTableMenu.this.inputSlot.getItem());
            }
        });
        this.addStandardInventorySlots(inventory, 8, 84);
        this.addDataSlot(this.selectedRecipeIndex);
    }

    public int getSelectedRecipeIndex() {
        return this.selectedRecipeIndex.get();
    }

    public boolean hasInputItem() {
        return this.inputSlot.hasItem();
    }

    public ItemStack getInputItem() {
        return this.inputSlot.getItem();
    }

    public boolean stillValid(final Player player) {
        return stillValid(this.access, player, ModBlocks.SEWING_TABLE);
    }

    public boolean clickMenuButton(final Player player, final int buttonId) {
        if (this.selectedRecipeIndex.get() == buttonId) {
            return false;
        } else {
            if (buttonId >= 0) {
                this.selectedRecipeIndex.set(buttonId);
                if (this.isValidRecipeIndex(buttonId)) {
                    this.setupResultSlot(buttonId);
                }
            }

            return true;
        }
    }

    private boolean isValidRecipeIndex(final int buttonId) {
        return buttonId >= 0 && buttonId < this.recipesForInput.size();
    }

    public void slotsChanged(final Container container) {
        ItemStack input = this.inputSlot.getItem();
        if (!ItemStack.isSameItemSameComponents(input, this.input)) {
            this.input = input.copy();
            this.setupRecipeList(input);
        }

    }

    private void setupRecipeList(final ItemStack item) {
        this.selectedRecipeIndex.set(-1);
        this.resultSlot.set(ItemStack.EMPTY);
        if (!item.isEmpty() && this.level instanceof ServerLevel serverLevel) {
            this.recipesForInput = serverLevel.recipeAccess().getAllMatches(ModRecipes.SEWING_TYPE, new SingleRecipeInput(item), serverLevel).toList();
        } else {
            this.recipesForInput = List.of();
        }

    }

    private void setupResultSlot(final int index) {
        if (this.isValidRecipeIndex(index)) {
            RecipeHolder<SewingTableRecipe> recipe = (RecipeHolder)this.recipesForInput.get(index);
            this.resultContainer.setRecipeUsed(recipe);
            this.resultSlot.set(((SewingTableRecipe)recipe.value()).assemble(new SingleRecipeInput(this.container.getItem(0))));
        } else {
            this.resultSlot.set(ItemStack.EMPTY);
            this.resultContainer.setRecipeUsed((RecipeHolder)null);
        }

        this.broadcastChanges();
    }

    public MenuType<?> getType() {
        return ModMenuTypes.SEWING_TABLE;
    }

    public void registerUpdateListener(final Runnable slotUpdateListener) {
        this.slotUpdateListener = slotUpdateListener;
    }

    public boolean canTakeItemForPickAll(final ItemStack carried, final Slot target) {
        return target.container != this.resultContainer && super.canTakeItemForPickAll(carried, target);
    }

    public ItemStack quickMoveStack(final Player player, final int slotIndex) {
        ItemStack clicked = ItemStack.EMPTY;
        Slot slot = (Slot)this.slots.get(slotIndex);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            Item item = stack.getItem();
            clicked = stack.copy();
            if (slotIndex == 1) {
                item.onCraftedBy(stack, player);
                if (!this.moveItemStackTo(stack, 2, 38, true)) {
                    return ItemStack.EMPTY;
                }

                slot.onQuickCraft(stack, clicked);
            } else if (slotIndex == 0) {
                if (!this.moveItemStackTo(stack, 2, 38, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.is(SEWABLE_TAG)) {
                if (!this.moveItemStackTo(stack, 0, 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (slotIndex >= 2 && slotIndex < 29) {
                if (!this.moveItemStackTo(stack, 29, 38, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (slotIndex >= 29 && slotIndex < 38 && !this.moveItemStackTo(stack, 2, 29, false)) {
                return ItemStack.EMPTY;
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            }

            slot.setChanged();
            if (stack.getCount() == clicked.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, stack);
            if (slotIndex == 1) {
                player.drop(stack, false, Prediction.PREDICTED);
            }

            this.broadcastChanges();
        }

        return clicked;
    }

    public void removed(final Player player) {
        super.removed(player);
        this.resultContainer.removeItemNoUpdate(1);
        this.access.execute((level, pos) -> this.clearContainer(player, this.container));
    }
}
