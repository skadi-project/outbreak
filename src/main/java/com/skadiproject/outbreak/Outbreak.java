package com.skadiproject.outbreak;

import org.slf4j.Logger;

import java.util.function.Supplier;

import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.RegistryBuilder;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import com.skadiproject.outbreak.entity.InfectedZombie;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(Outbreak.MODID)
public class Outbreak {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "outbreak";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    // Create a Deferred Register to hold Blocks which will all be registered under the "outbreak" namespace
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    // Create a Deferred Register to hold Items which will all be registered under the "outbreak" namespace
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    // Create a Deferred Register to hold CreativeModeTabs which will all be registered under the "outbreak" namespace
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // Create a Deferred Register to hold EntityTypes which will all be registered under the "outbreak" namespace
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);

    // S4.1: вложения данных (данные заражения игрока)
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);

    // 1.3.1 (S40.1): признак иммунитета к заражению (выдаётся лечением антидотом)
    public static final Supplier<AttachmentType<Boolean>> INFECTION_IMMUNITY =
            ATTACHMENT_TYPES.register("infection_immunity",
                    () -> AttachmentType.builder(() -> false)
                            .serialize(com.mojang.serialization.Codec.BOOL)
                            .build());

    // 1.3.1 (S40.6, решение 27): таймер лечения зомби-жителя (тики; 0 — не лечится).
    // Зомби-житель — ванильный класс, состояние живёт во вложении и переживает перезапуск
    public static final Supplier<AttachmentType<Integer>> ZOMBIE_VILLAGER_CURE =
            ATTACHMENT_TYPES.register("zombie_villager_cure",
                    () -> AttachmentType.<Integer>builder(() -> 0)
                            .serialize(com.mojang.serialization.Codec.INT, ticks -> ticks > 0)
                            .build());

    // S5.7: тип глобального модификатора лута (лекарства в сундуках структур)
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> GLOBAL_LOOT_MODIFIER_SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MODID);    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<MedicalLootModifier>> MEDICAL_LOOT_MODIFIER_TYPE =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("medical_loot", () -> MedicalLootModifier.CODEC);
    // S10.3: стержни ифрита в сундуках крепостей Нижнего мира
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<NetherLootModifier>> NETHER_LOOT_MODIFIER_TYPE =
            GLOBAL_LOOT_MODIFIER_SERIALIZERS.register("nether_loot", () -> NetherLootModifier.CODEC);

    // S23.1: компонент данных яйца призыва (вид или носитель)
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENT_TYPES =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ZombieSpawn>> ZOMBIE_SPAWN =
            DATA_COMPONENT_TYPES.register("zombie_spawn", () -> DataComponentType.<ZombieSpawn>builder()
                    .persistent(ZombieSpawn.CODEC)
                    .networkSynchronized(ZombieSpawn.STREAM_CODEC)
                    .build());

    /**
     * S4.1: данные заражения на игроке (стадия, таймеры, счётчик Нижнего мира,
     * дебаффы). Сериализуется автоматически, поэтому заражение переживает
     * выход из мира. Без copyOnDeath: после смерти игрок возрождается здоровым
     * (PLAN.md раздел 6).
     */
    public static final Supplier<AttachmentType<InfectionData>> INFECTION_DATA =
            ATTACHMENT_TYPES.register("infection_data",
                    () -> AttachmentType.serializable(InfectionData::new).build());

    // 1.4.0 (S44.1): прочность частей тела игрока (PLAN.md 1.4.0 раздел 2).
    // Сериализуется автоматически, переживает перезапуск; отсутствие данных
    // у старых игроков = все части здоровы. Без copyOnDeath: при смерти
    // LimbData.restoreFull() вызывается обработчиком (limb.resetOnDeath)
    public static final Supplier<AttachmentType<LimbData>> LIMB_DATA =
            ATTACHMENT_TYPES.register("limb_data",
                    () -> AttachmentType.serializable(LimbData::new).build());
    
    // Register the InfectedZombie entity
    public static final DeferredHolder<EntityType<?>, EntityType<InfectedZombie>> INFECTED_ZOMBIE = ENTITY_TYPES.register("infected_zombie", 
        () -> EntityType.Builder.<InfectedZombie>of(InfectedZombie::new, MobCategory.MONSTER)
            .sized(0.6F, 1.95F)
            .build("infected_zombie"));

    // S9.2: ящик с припасами (событие supply_drop)
    public static final DeferredBlock<SupplyCrateBlock> SUPPLY_CRATE =
            BLOCKS.register("supply_crate", () -> new SupplyCrateBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.WOOD)
                            .strength(2.0F, 6.0F)
                            .noOcclusion()));
    public static final DeferredItem<BlockItem> SUPPLY_CRATE_ITEM =
            ITEMS.registerSimpleBlockItem("supply_crate", SUPPLY_CRATE);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SupplyCrateBlockEntity>> SUPPLY_CRATE_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register("supply_crate", () -> BlockEntityType.Builder
                    .of(SupplyCrateBlockEntity::new, SUPPLY_CRATE.get()).build(null));

    // S3.6: заражённое мясо — падает с зомби-версий животных, в сыром виде вредно
    // (шанс заражения игрока подключается в S4, очистка антисептиком — в S5)
    public static final DeferredItem<Item> INFECTED_MEAT = ITEMS.registerSimpleItem("infected_meat",
            new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(4).saturationModifier(0.1F)
                    .effect(() -> new MobEffectInstance(MobEffects.HUNGER, 600, 1), 0.8F)
                    .build()));

    // --- S5.1: предметы лечения (PLAN.md раздел 8) --------------------------

    public static final DeferredItem<Item> BANDAGE = ITEMS.registerItem("bandage",
            props -> new MedicalItem(props, "item.outbreak.bandage.desc", MedicalItem.UseKind.BANDAGE),
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> PILLS = ITEMS.registerItem("pills",
            props -> new MedicalItem(props, "item.outbreak.pills.desc", MedicalItem.UseKind.PILLS),
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> MEDKIT = ITEMS.registerItem("medkit",
            props -> new MedicalItem(props, "item.outbreak.medkit.desc", MedicalItem.UseKind.MEDKIT),
            new Item.Properties().stacksTo(4));
    // Пустой шприц — заготовка для антидота
    public static final DeferredItem<Item> EMPTY_SYRINGE = ITEMS.registerItem("empty_syringe",
            props -> new MedicalItem(props, "item.outbreak.empty_syringe.desc", MedicalItem.UseKind.CRAFT_ONLY),
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> ANTIDOTE_SYRINGE = ITEMS.registerItem("antidote_syringe",
            props -> new MedicalItem(props, "item.outbreak.antidote_syringe.desc", MedicalItem.UseKind.SYRINGE),
            new Item.Properties().stacksTo(16));
    // 1.4.0 (S46.1): шина — фиксирует сломанную руку/ногу (PLAN 1.4.0 раздел 4.1)
    public static final DeferredItem<Item> SPLINT = ITEMS.registerItem("splint",
            props -> new MedicalItem(props, "item.outbreak.splint.desc", MedicalItem.UseKind.SPLINT),
            new Item.Properties().stacksTo(16));
    // Антисептик — 4 применения (S5.6): durability вместо стака;
    // в крафте очистки возвращает себя с прочностью на 1 меньше
    public static final DeferredItem<Item> ANTISEPTIC = ITEMS.registerItem("antiseptic",
            props -> new AntisepticItem(props, "item.outbreak.antiseptic.desc"),
            new Item.Properties().durability(4).setNoRepair());
    // S8.4: редкая сыворотка — трофей боссов, гарантированное лечение любой стадии.
    // S29.1: перелив (ENCHANTMENT_GLINT_OVERRIDE, как у зачарованного золотого
    // яблока) — свойство предмета, поэтому стеки из миров 1.2.0 тоже блестят.
    public static final DeferredItem<Item> BOSS_SERUM = ITEMS.registerItem("boss_serum",
            props -> new MedicalItem(props, "item.outbreak.boss_serum.desc", MedicalItem.UseKind.SERUM),
            new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC).stacksTo(4)
                    .component(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));

    // S23.1: яйцо призыва — один предмет для всех зомби мода; содержимое
    // (вид или носитель) в компоненте zombie_spawn; только Креатив (PLAN 1.2, раздел 5)
    public static final DeferredItem<InfectedZombieEggItem> INFECTED_ZOMBIE_EGG =
            ITEMS.register("infected_zombie_egg", () -> new InfectedZombieEggItem(new Item.Properties().stacksTo(64)));

    // S22.1: вкладка мода «Outbreak» (PLAN 1.2): название по ключу `itemGroup.outbreak`,
    // иконка — шприц с антидотом (лениво, с запасным вариантом), поле поиска,
    // положение после ванильных вкладок (TAB_SPEC.md, разделы 1–3).
    // Содержимое строится из реестров в S22.2.
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> OUTBREAK_TAB =
            CREATIVE_MODE_TABS.register("outbreak", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.outbreak"))
                    .icon(Outbreak::tabIcon)
                    .withSearchBar()
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .displayItems(CreativeTabContent::displayItems)
                    .build());

    /**
     * S22.1: иконка вкладки — шприц с антидотом. Создаётся лениво при
     * построении вкладки; при ошибке возвращается пустой стек
     * (вкладка остаётся видимой, предупреждение один раз).
     */
    private static ItemStack tabIcon() {
        try {
            return ANTIDOTE_SYRINGE.get().getDefaultInstance();
        } catch (Exception e) {
            LOGGER.warn("[Outbreak] Не удалось создать иконку вкладки: {}", e.toString());
            return ItemStack.EMPTY;
        }
    }

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public Outbreak(IEventBus modEventBus, ModContainer modContainer) {
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register the Deferred Register to the mod event bus so blocks get registered
        BLOCKS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so items get registered
        ITEMS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so tabs get registered
        CREATIVE_MODE_TABS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so entity types get registered
        ENTITY_TYPES.register(modEventBus);
        // S9.2: блочные сущности (ящик с припасами)
        BLOCK_ENTITY_TYPES.register(modEventBus);
        // S11.1: звуковые события мода (sounds.json)
        OutbreakSounds.SOUND_EVENTS.register(modEventBus);
        // S4.1: вложения данных (заражение игрока)
        ATTACHMENT_TYPES.register(modEventBus);
        // S5.7: сериализаторы глобальных модификаторов лута
        GLOBAL_LOOT_MODIFIER_SERIALIZERS.register(modEventBus);
        // S23.1: типы компонентов данных (яйцо призыва)
        DATA_COMPONENT_TYPES.register(modEventBus);
        // Атрибуты сущности (здоровье, скорость и т. д.) — как у ванильного зомби
        modEventBus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(INFECTED_ZOMBIE.get(), createZombieAttributes());
        });

        // Register ourselves for server and other game events we are interested in.
        // Note that this is necessary if and only if we want *this* class (Outbreak) to respond directly to events.
        // Do not add this line if there are no @SubscribeEvent-annotated functions in this class, like onServerStarting() below.
        NeoForge.EVENT_BUS.register(this);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        // Клиентский конфиг HUD (config/outbreak-client.toml)
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }


    private void commonSetup(FMLCommonSetupEvent event) {
        // Конфиг загружен: версия и число видов видны в логе при отладке
        LOGGER.debug("Outbreak common setup, config loaded");

        // Log config values with debug level
        LOGGER.debug("Config values:");
        LOGGER.debug("  Spawn infected: {}", Config.SPAWN_INFECTED.get());
        LOGGER.debug("  Spawn chance: {}%", Config.SPAWN_CHANCE.get());
        LOGGER.debug("  Viral propagation: {}", Config.VIRAL_PROPAGATION.get());
        LOGGER.debug("  Viral radius: {} blocks", Config.VIRAL_RADIUS.get());
        LOGGER.debug("  Viral chance: {}%", Config.VIRAL_CHANCE.get());
        LOGGER.debug("  Player immunity: {}", Config.PLAYER_IMMUNITY.get());
        LOGGER.debug("  Infection display: {}", Config.INFECTION_DISPLAY.get());
        LOGGER.debug("  Infection decay: {} ticks", Config.INFECTION_DECAY.get());
        LOGGER.debug("  Max infection: {}", Config.MAX_INFECTION.get());
        LOGGER.debug("  Infected drop items: {}", Config.INFECTED_DROP_ITEMS.get());
        LOGGER.debug("  Infected loot chance: {}%", Config.INFECTED_LOOT_CHANCE.get());
        LOGGER.debug("  Weather affected: {}", Config.WEATHER_AFFECTED.get());
        LOGGER.debug("  Night only: {}", Config.NIGHT_ONLY.get());
        LOGGER.debug("  Debug logging: {}", Config.DEBUG.get());

        // Register debug log listener for wave and day events
        WaveEvents.register(new DebugLogListener());
        // S23.2: поведение раздатчика для яйца призыва
        event.enqueueWork(() -> DispenserBlock.registerBehavior(Outbreak.INFECTED_ZOMBIE_EGG.get(),
                InfectedZombieEggItem.DISPENSE_BEHAVIOR));
        // Анонс начала волны: title + звук для игроков Верхнего мира (S2.4)
        WaveEvents.register(new WaveStartAnnouncer());
        // S3.3: замена уже существующих мобов при старте волны
        WaveEvents.register(new ExistingMobReplacer());
        // S7.1: при смене волны обновлять умения живых зомби
        WaveEvents.register(new WaveEventListener() {
            @Override
            public void onWaveStart(ServerLevel world, int wave) {
                ZombieSkillManager.onWaveStart(world, wave);
            }

            @Override
            public void onDayStart(ServerLevel world, int day) {
                // Умения меняются только с волнами
            }
        });
    }

    // S22.3: обработчик BuildCreativeModeTabContentsEvent удалён — предметы мода
    // больше не добавляются в ванильные вкладки (Building Blocks, Tools and
    // Utilities), они живут только во вкладке «Outbreak» (TAB_SPEC.md, раздел 6).
    // Проверка: CreativeTabGameTest.vanillaTabsHaveNoModItems.

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        // Register mod commands
        CommandHandler.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onAddReloadListeners(AddReloadListenerEvent event) {
        // S6.1: data-driven реестр видов зомби (data/outbreak/zombie_variants/)
        ZombieVariants.register(event);
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        // Send initial wave sync to the player
        if (event.getEntity() instanceof ServerPlayer player) {
            sendToClient(player);
            // Also send zombie cap
            ZombieSyncPacket zombiePacket = new ZombieSyncPacket(Config.MAX_ZOMBIES_PER_PLAYER.get());
            PacketDistributor.sendToPlayer(player, zombiePacket);
            // S4.6: текущая стадия заражения для клиентских симптомов
            InfectionSyncPacket.sendCurrent(player);
            // 1.4.0 (S47.1): состояние частей для HUD (принудительно, без фильтра)
            LimbSyncPacket.sendCurrent(player);
            // S9.3: активные события (визуальные эффекты кровавой/голубой луны)
            ServerLevel overworld = player.serverLevel().getServer().overworld();
            EventSyncPacket.sendToPlayer(player, overworld);
            if (player.serverLevel() == overworld) {
                EventState.get(overworld).activeNotices(overworld).forEach(player::sendSystemMessage);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EventSyncPacket.sendToPlayer(player, player.serverLevel().getServer().overworld());
        }
    }

    @SubscribeEvent
    public void onLevelLoad(LevelEvent.Load event) {
        // Send wave sync to all players when world is loaded
        if (event.getLevel() instanceof ServerLevel level) {
            // Состояние волны общее для мира: всегда берём из Верхнего мира,
            // иначе загрузка Нижнего мира/Энда перезапишет HUD нулями
            ServerLevel overworld = level.getServer().overworld();
            if (overworld == null) {
                return;
            }
            if (Config.DEBUG.get()) {
                LOGGER.info("[Outbreak] World loaded ({}), sending initial sync to players",
                        level.dimension().location());
                LOGGER.info("[Outbreak] Forced madness: {}", Config.FORCED_MADNESS.get());
                LOGGER.info("[Outbreak] Wave state: wave={}, day={}, time={}",
                        WaveState.get(overworld).getWave(),
                        WaveState.get(overworld).getDay(),
                        WaveState.get(overworld).getTimeToNextWave()
                );
            }
            for (ServerPlayer player : level.players()) {
                // Send wave sync packet
                WaveSyncPacket wavePacket = new WaveSyncPacket(
                        WaveState.get(overworld).getWave(),
                        WaveState.get(overworld).getDay(),
                        WaveState.get(overworld).getTimeToNextWave(),
                        WaveState.get(overworld).isMadness() || Config.FORCED_MADNESS.get()
                );
                PacketDistributor.sendToPlayer(player, wavePacket);

                // Send zombie sync packet
                ZombieSyncPacket zombiePacket = new ZombieSyncPacket(Config.MAX_ZOMBIES_PER_PLAYER.get());
                PacketDistributor.sendToPlayer(player, zombiePacket);
            }
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        LOGGER.info("Server stopped");
    }

    /**
     * Отправляет пакет с текущим состоянием волны игроку.
     * Вызывается при входе игрока в мир и при изменении волны/суток/безумия.
     */
    public static void sendToClient(ServerPlayer player) {
        // Состояние волны общее для мира: всегда читаем из Верхнего мира
        WaveState waveState = WaveState.get(player.serverLevel().getServer().overworld());
        WaveSyncPacket packet = new WaveSyncPacket(
            waveState.getWave(),
            waveState.getDay(),
            waveState.getTimeToNextWave(),
            waveState.isMadness() || Config.FORCED_MADNESS.get()
        );
        PacketDistributor.sendToPlayer(player, packet);
    }

    /**
     * Атрибуты InfectedZombie — те же, что у ванильного зомби.
     */
    private static AttributeSupplier createZombieAttributes() {
        return net.minecraft.world.entity.monster.Zombie.createAttributes().build();
    }
}
