package mage.cards.y;

import mage.MageInt;
import mage.abilities.TriggeredAbilityImpl;
import mage.abilities.common.SimpleStaticAbility;
import mage.abilities.effects.common.DrawCardSourceControllerEffect;
import mage.abilities.effects.common.DrawCardTargetEffect;
import mage.abilities.effects.common.continuous.GainAbilityControlledSpellsEffect;
import mage.abilities.keyword.AssistAbility;
import mage.cards.Card;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.constants.CardType;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.constants.Zone;
import mage.filter.common.FilterNonlandCard;
import mage.filter.predicate.ObjectSourcePlayer;
import mage.filter.predicate.ObjectSourcePlayerPredicate;
import mage.game.Game;
import mage.game.events.GameEvent;
import mage.game.stack.Spell;
import mage.target.targetpointer.FixedTarget;
import mage.watchers.common.CastSpellLastTurnWatcher;

import java.util.UUID;

/**
 * @author Pancreasz
 */
public final class YumeChroniclerOfValor extends CardImpl {

    private static final FilterNonlandCard filter = new FilterNonlandCard("the first spell you cast during each of your turns");

    static {
        filter.add(YumeChroniclerOfValorPredicate.instance);
    }

    public YumeChroniclerOfValor(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{1}{W}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.HUMAN);
        this.subtype.add(SubType.DRUID);
        this.power = new MageInt(1);
        this.toughness = new MageInt(2);

        // The first spell you cast during each of your turns has assist.
        this.addAbility(new SimpleStaticAbility(new GainAbilityControlledSpellsEffect(new AssistAbility(), filter)
                .setText("The first spell you cast during each of your turns has assist")));

        // When you cast that spell, if another player spent mana to cast it, you and that player each draw a card.
        this.addAbility(new YumeChroniclerOfValorTriggeredAbility());
    }

    private YumeChroniclerOfValor(final YumeChroniclerOfValor card) {
        super(card);
    }

    @Override
    public YumeChroniclerOfValor copy() {
        return new YumeChroniclerOfValor(this);
    }
}

enum YumeChroniclerOfValorPredicate implements ObjectSourcePlayerPredicate<Card> {
    instance;

    @Override
    public boolean apply(ObjectSourcePlayer<Card> input, Game game) {
        CastSpellLastTurnWatcher watcher = game.getState().getWatcher(CastSpellLastTurnWatcher.class);
        return watcher != null
                && game.isActivePlayer(input.getPlayerId())
                && watcher.getAmountOfSpellsPlayerCastOnCurrentTurn(input.getPlayerId()) == 0;
    }

    @Override
    public String toString() {
        return "The first spell you cast during each of your turns";
    }
}

class YumeChroniclerOfValorTriggeredAbility extends TriggeredAbilityImpl {

    YumeChroniclerOfValorTriggeredAbility() {
        super(Zone.BATTLEFIELD, new DrawCardSourceControllerEffect(1).setText("you"));
        this.addEffect(new DrawCardTargetEffect(1).setText("and that player each draw a card"));
        setTriggerPhrase("When you cast that spell, if another player spent mana to cast it, ");
    }

    private YumeChroniclerOfValorTriggeredAbility(final YumeChroniclerOfValorTriggeredAbility ability) {
        super(ability);
    }

    @Override
    public YumeChroniclerOfValorTriggeredAbility copy() {
        return new YumeChroniclerOfValorTriggeredAbility(this);
    }

    @Override
    public boolean checkEventType(GameEvent event, Game game) {
        return event.getType() == GameEvent.EventType.SPELL_CAST;
    }

    @Override
    public boolean checkTrigger(GameEvent event, Game game) {
        CastSpellLastTurnWatcher watcher = game.getState().getWatcher(CastSpellLastTurnWatcher.class);
        if (!isControlledBy(event.getPlayerId())
                || !game.isActivePlayer(getControllerId())
                || watcher == null
                || watcher.getAmountOfSpellsPlayerCastOnCurrentTurn(getControllerId()) != 1) {
            return false;
        }
        Spell spell = game.getSpell(event.getTargetId());
        // only assist lets another player pay for a spell
        UUID helperId = spell == null ? null : AssistAbility.getAssistingPlayer(spell, game);
        if (helperId == null) {
            return false;
        }
        this.getEffects().get(1).setTargetPointer(new FixedTarget(helperId));
        return true;
    }
}
