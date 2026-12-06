package karashokleo.spell_wheel;

import net.minecraft.client.resource.language.I18n;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.spell_engine.SpellEngineMod;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellHelper;
import net.spell_engine.internals.SpellRegistry;
import net.spell_power.api.SpellPower;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

public final class SpellTooltipHelper
{
    private SpellTooltipHelper()
    {
    }

    public static Text getSpellDescription(Identifier spellId, PlayerEntity player, ItemStack stack)
    {
        Spell spell = SpellRegistry.getSpell(spellId);
        if (spell == null)
        {
            return Text.empty();
        }
        String desc = formatDescription(spellId, spell, player, stack).trim();
        return desc.isEmpty() ? Text.empty() : Text.literal(desc);
    }

    public static List<Text> getSpellCastInfo(Identifier spellId, PlayerEntity player, ItemStack stack)
    {
        Spell spell = SpellRegistry.getSpell(spellId);
        if (spell == null)
        {
            return List.of();
        }

        List<Text> castInfo = new ArrayList<>();
        if (SpellHelper.isInstant(spell))
        {
            castInfo.add(Text.translatable("spell.tooltip.cast_instant").formatted(Formatting.GOLD));
        } else
        {
            float castDuration = SpellHelper.getCastDuration(player, spell, stack);
            String castText = I18n.translate(keyWithPlural("spell.tooltip.cast_time", castDuration))
                .replace("{duration}", formatNumber(castDuration));
            castInfo.add(Text.literal(castText).formatted(Formatting.GOLD));
        }

        if (spell.range > 0)
        {
            String rangeText = I18n.translate(keyWithPlural("spell.tooltip.range", spell.range))
                .replace("{range}", formatNumber(spell.range));
            castInfo.add(Text.literal(rangeText).formatted(Formatting.GOLD));
        }

        float cooldown = SpellHelper.getCooldownDuration(player, spell, stack);
        if (cooldown > 0)
        {
            var cooldownText = spell.cost != null && spell.cost.cooldown_proportional
                ? Text.translatable("spell.tooltip.cooldown.proportional")
                : Text.literal(I18n.translate(keyWithPlural("spell.tooltip.cooldown", cooldown))
                .replace("{duration}", formatNumber(cooldown)));
            castInfo.add(cooldownText.formatted(Formatting.GOLD));
        }

        boolean ammoAllowed = SpellEngineMod.config == null || SpellEngineMod.config.spell_cost_item_allowed;
        if (ammoAllowed && spell.cost != null && spell.cost.item_id != null && !spell.cost.item_id.isEmpty())
        {
            Identifier itemId = Identifier.tryParse(spell.cost.item_id);
            Item ammoItem = itemId != null ? Registries.ITEM.get(itemId) : Items.AIR;
            if (ammoItem != Items.AIR)
            {
                String ammoText = I18n.translate(keyWithPlural("spell.tooltip.ammo", 1))
                    .replace("{item}", I18n.translate(ammoItem.getTranslationKey()));
                boolean satisfied = SpellHelper.ammoForSpell(player, spell, stack).satisfied();
                castInfo.add(Text.literal(ammoText).formatted(satisfied ? Formatting.GREEN : Formatting.RED));
            }
        }

        return castInfo;
    }

    private static String formatDescription(Identifier spellId, Spell spell, PlayerEntity player, ItemStack stack)
    {
        String desc = I18n.translate("spell." + spellId.getNamespace() + "." + spellId.getPath() + ".description");
        var power = SpellPower.getSpellPower(spell.school, player);

        if (spell.release != null)
        {
            var target = spell.release.target;
            Spell.ProjectileData projectile = null;
            Spell.LaunchProperties launch = null;
            if (target.projectile != null)
            {
                projectile = target.projectile.projectile;
                launch = target.projectile.launch_properties;
            } else if (target.meteor != null)
            {
                projectile = target.meteor.projectile;
                launch = target.meteor.launch_properties;
            }
            if (projectile != null)
            {
                var perks = projectile.perks;
                if (perks.ricochet > 0)
                {
                    desc = desc.replace("{ricochet}", formatNumber(perks.ricochet));
                }
                if (perks.bounce > 0)
                {
                    desc = desc.replace("{bounce}", formatNumber(perks.bounce));
                }
                if (perks.pierce > 0)
                {
                    desc = desc.replace("{pierce}", formatNumber(perks.pierce));
                }
                if (perks.chain_reaction_size > 0)
                {
                    desc = desc.replace("{chain_reaction_size}", formatNumber(perks.chain_reaction_size));
                }
            }
            if (launch != null && launch.extra_launch_count > 0)
            {
                desc = desc.replace("{extra_launch}", formatNumber(launch.extra_launch_count));
            }
            Spell.Release.Target.Cloud cloud = target.clouds != null && target.clouds.length > 0 ? target.clouds[0] : target.cloud;
            if (cloud != null)
            {
                if (cloud.time_to_live_seconds > 0)
                {
                    desc = desc.replace("{cloud_duration}", formatNumber(cloud.time_to_live_seconds));
                }
                desc = desc.replace("{cloud_radius}", formatNumber(cloud.volume.combinedRadius(power)));
            }
        }

        if (spell.impact != null)
        {
            var estimated = SpellHelper.estimate(spell, player, stack);
            for (var impact : spell.impact)
            {
                switch (impact.action.type)
                {
                    case DAMAGE -> desc = replaceTokens(desc, "damage", estimated.damage());
                    case HEAL -> desc = replaceTokens(desc, "heal", estimated.heal());
                    case STATUS_EFFECT ->
                    {
                        var effect = impact.action.status_effect;
                        desc = desc.replace("{effect_amplifier}", Integer.toString(effect.amplifier + 1));
                        desc = desc.replace("{effect_duration}", formatNumber(effect.duration));
                    }
                    case TELEPORT ->
                    {
                        if (impact.action.teleport.mode == Spell.Impact.Action.Teleport.Mode.FORWARD)
                        {
                            desc = desc.replace("{teleport_distance}", formatNumber(impact.action.teleport.forward.distance));
                        }
                    }
                    default ->
                    {
                    }
                }
            }
            if (spell.area_impact != null)
            {
                desc = desc.replace("{impact_range}", formatNumber(spell.area_impact.combinedRadius(power)));
            }
        }

        return desc;
    }

    private static String replaceTokens(String text, String token, List<SpellHelper.EstimatedValue> values)
    {
        boolean indexed = values.size() > 1;
        for (int i = 0; i < values.size(); i++)
        {
            var value = values.get(i);
            String placeholder = indexed ? "{" + token + "_" + (i + 1) + "}" : "{" + token + "}";
            String formatted = value.min() == value.max()
                ? formatNumber((float) value.min())
                : formatNumber((float) value.min()) + " - " + formatNumber((float) value.max());
            text = text.replace(placeholder, formatted);
        }
        return text;
    }

    private static String formatNumber(float value)
    {
        var format = new DecimalFormat();
        format.setMaximumFractionDigits(1);
        format.setGroupingUsed(false);
        return format.format(value);
    }

    private static String keyWithPlural(String key, float value)
    {
        return value != 1 ? key + ".plural" : key;
    }
}
