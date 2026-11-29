package cz.maxtechnik.ntrials;

import com.mojang.logging.LogUtils;
import cz.maxtechnik.ntrials.entity.WindBurstHelper;
import cz.maxtechnik.ntrials.init.basic.NTrialsModBlocks;
import cz.maxtechnik.ntrials.init.basic.NTrialsModItems;
import cz.maxtechnik.ntrials.init.basic.NTrialsModSounds;
import cz.maxtechnik.ntrials.init.basic.NTrialsModTabs;
import cz.maxtechnik.ntrials.init.events.NTrialsMod_ModModEvents;
import cz.maxtechnik.ntrials.init.other.*;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
@SuppressWarnings("removal")
@Mod(NTrialsMod.MODID)
public class NTrialsMod{
	public static final String MODID="ntrials";
	public static final Logger LOGGER=LogUtils.getLogger();
	public NTrialsMod(){
		IEventBus modEventBus=FMLJavaModLoadingContext.get().getModEventBus();
		modEventBus.addListener(this::commonSetup);
		MinecraftForge.EVENT_BUS.register(this);
		NTrialsModBlocks.REGISTRY.register(modEventBus);
		NTrialsModItems.REGISTRY.register(modEventBus);
		NTrialsModEntityTypes.REGISTRY.register(modEventBus);
		NTrialsModParticles.REGISTRY.register(modEventBus);
		NTrialsModTabs.REGISTER.register(modEventBus);
		NTrialsModMobEffects.REGISTER.register(modEventBus);
		NTrialsModPotions.REGISTER.register(modEventBus);
		NTrialsModBlockEntities.register(modEventBus);
		NTrialsModSounds.REGISTER.register(modEventBus);
		NTrialsModEnchantments.REGISTER.register(modEventBus);
		NTrialsModPatterns.REGISTRY.register(modEventBus);
		NTrialsModDecoratedPotPatterns.REGISTRY.register(modEventBus);
	}
	private void commonSetup(final FMLCommonSetupEvent event){
		LOGGER.info("NewTrials: Common Setup");
		event.enqueueWork(NTrialsMod_ModModEvents::setupOxidation);
		event.enqueueWork(NTrialsMod_ModModEvents::setupDispenserBehaviors);
		event.enqueueWork(NTrialsModPotions::setupBrewingRecipes);
	}
	@SubscribeEvent
	public void onServerStarting(ServerStartingEvent event){
		LOGGER.info("NewTrials: Server Starting");
	}
	@Mod.EventBusSubscriber(modid=MODID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
	public static class ClientModEvents{
		@SubscribeEvent
		public static void onClientSetup(FMLClientSetupEvent event){
			LOGGER.info("NewTrials: Client Setup");
		}
	}
	public static void adv(ServerPlayer player,ResourceLocation adv_path){
		if(player.getServer()==null) return;
		Advancement adv=player.getServer().getAdvancements().getAdvancement(adv_path);
		if(adv==null) return;
		AdvancementProgress ap=player.getAdvancements().getOrStartProgress(adv);
		if(!ap.isDone()){
			for(String criteria: ap.getRemainingCriteria())
				player.getAdvancements().award(adv,criteria);
		}
	}
	@SubscribeEvent
	public void onPlayerFall(LivingFallEvent event){
		if(!(event.getEntity() instanceof net.minecraft.world.entity.player.Player player)) return;
		if(player.level().isClientSide()) return;
		CompoundTag data=player.getPersistentData();
		if(!data.contains(WindBurstHelper.TAG_LAUNCH_TIME)) return;
		long launchTime=data.getLong(WindBurstHelper.TAG_LAUNCH_TIME);
		long elapsed=player.level().getGameTime()-launchTime;
		if(elapsed>=0&&elapsed<=200){
			double launchY=data.getDouble(WindBurstHelper.TAG_LAUNCH_Y);
			double heightGained=(player.getY()+event.getDistance())-launchY;
			if(heightGained>=7.0D&&player instanceof ServerPlayer serverPlayer){
				adv(serverPlayer,ResourceLocation.fromNamespaceAndPath(MODID,"who_needs_rockets"));
			}
			double dropBelowLaunch=launchY-player.getY();
			if(dropBelowLaunch<=1.0D){
				event.setDamageMultiplier(0.0F);
				event.setDistance(0.0F);
			}else{
				event.setDistance((float)dropBelowLaunch);
			}
		}
		data.remove(WindBurstHelper.TAG_LAUNCH_TIME);
		data.remove(WindBurstHelper.TAG_LAUNCH_Y);
	}
}


