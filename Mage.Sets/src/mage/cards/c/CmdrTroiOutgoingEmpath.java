package mage.cards.c;

import mage.MageInt;
import mage.abilities.Ability;
import mage.abilities.common.SimpleActivatedAbility;
import mage.abilities.costs.common.TapSourceCost;
import mage.abilities.effects.OneShotEffect;
import mage.abilities.keyword.VigilanceAbility;
import mage.cards.Card;
import mage.cards.CardImpl;
import mage.cards.CardSetInfo;
import mage.cards.CardsImpl;
import mage.constants.CardType;
import mage.constants.Outcome;
import mage.constants.SubType;
import mage.constants.SuperType;
import mage.filter.FilterOpponent;
import mage.filter.FilterPlayer;
import mage.filter.StaticFilters;
import mage.filter.predicate.other.ActivePlayerPredicate;
import mage.game.Game;
import mage.game.stack.Spell;
import mage.players.Player;
import mage.target.TargetPlayer;
import mage.util.CardUtil;

import java.util.UUID;

/**
 * @author Pancreasz
 */
public final class CmdrTroiOutgoingEmpath extends CardImpl {

    private static final FilterPlayer filter = new FilterOpponent("opponent whose turn it is");

    static {
        filter.add(ActivePlayerPredicate.instance);
    }

    public CmdrTroiOutgoingEmpath(UUID ownerId, CardSetInfo setInfo) {
        super(ownerId, setInfo, new CardType[]{CardType.CREATURE}, "{2}{U}{R}");

        this.supertype.add(SuperType.LEGENDARY);
        this.subtype.add(SubType.BETAZOID);
        this.subtype.add(SubType.HUMAN);
        this.subtype.add(SubType.ADVISOR);
        this.power = new MageInt(3);
        this.toughness = new MageInt(3);

        // Vigilance
        this.addAbility(VigilanceAbility.getInstance());

        // {T}: Target opponent whose turn it is may cast a spell from their hand without paying its mana cost. If they do, you copy that spell. You may choose new targets for the copy. If they don't, you draw a card.
        Ability ability = new SimpleActivatedAbility(new CmdrTroiOutgoingEmpathEffect(), new TapSourceCost());
        ability.addTarget(new TargetPlayer(1, 1, false, filter));
        this.addAbility(ability);
    }

    private CmdrTroiOutgoingEmpath(final CmdrTroiOutgoingEmpath card) {
        super(card);
    }

    @Override
    public CmdrTroiOutgoingEmpath copy() {
        return new CmdrTroiOutgoingEmpath(this);
    }
}

class CmdrTroiOutgoingEmpathEffect extends OneShotEffect {

    CmdrTroiOutgoingEmpathEffect() {
        super(Outcome.Copy);
        staticText = "target opponent whose turn it is may cast a spell from their hand without paying its mana cost. "
                + "If they do, you copy that spell. You may choose new targets for the copy. If they don't, you draw a card";
    }

    private CmdrTroiOutgoingEmpathEffect(final CmdrTroiOutgoingEmpathEffect effect) {
        super(effect);
    }

    @Override
    public CmdrTroiOutgoingEmpathEffect copy() {
        return new CmdrTroiOutgoingEmpathEffect(this);
    }

    @Override
    public boolean apply(Game game, Ability source) {
        Player controller = game.getPlayer(source.getControllerId());
        Player opponent = game.getPlayer(getTargetPointer().getFirst(game, source));
        if (controller == null || opponent == null) {
            return false;
        }
        CmdrTroiOutgoingEmpathTracker tracker = new CmdrTroiOutgoingEmpathTracker();
        if (!CardUtil.castSpellWithAttributesForFree(
                opponent, source, game, new CardsImpl(opponent.getHand()), StaticFilters.FILTER_CARD, tracker
        )) {
            controller.drawCards(1, source, game);
        } else if (tracker.spell != null) {
            tracker.spell.createCopyOnStack(game, source, controller.getId(), true);
        }
        return true;
    }
}

class CmdrTroiOutgoingEmpathTracker implements CardUtil.SpellCastTracker {

    Spell spell;

    @Override
    public boolean checkCard(Card card, Game game) {
        return true;
    }

    @Override
    public void addCard(Card card, Ability source, Game game) {
        UUID mainCardId = card.getMainCard().getId();
        spell = game.getStack()
                .stream()
                .filter(Spell.class::isInstance)
                .map(Spell.class::cast)
                .filter(s -> s.getMainCard().getId().equals(mainCardId))
                .findFirst()
                .orElse(null);
    }
}
