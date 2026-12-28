package org.mage.test.serverside.cheats;

import mage.abilities.keyword.HasteAbility;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.counters.CounterType;
import mage.game.Game;
import mage.game.permanent.Permanent;
import mage.players.Player;
import mage.utils.BoardTool;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

import java.util.HashMap;
import java.util.Map;

public class BoardToolTest extends CardTestPlayerBase {

    private static void use(Game game, Player player, boolean testMode, String... fields) {
        Map<String, String> request = new HashMap<>();
        for (int i = 0; i < fields.length; i += 2) {
            request.put(fields[i], fields[i + 1]);
        }
        BoardTool.execute(game, player, request, testMode);
    }

    private static String find(Game game, String name) {
        return game.getBattlefield().getAllActivePermanents().stream()
                .filter(p -> p.getName().equals(name))
                .map(Permanent::getId)
                .findFirst().get().toString();
    }

    @Test
    public void test_Tokens_ExactAndSilent() {
        addCard(Zone.BATTLEFIELD, playerA, "Impact Tremors", 1); // Whenever a creature you control enters, 1 damage to each opponent
        addCard(Zone.BATTLEFIELD, playerA, "Doubling Season", 1);

        runCode("tokens", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> use(game, player, false,
                "kind", "token", "token", "GoblinToken", "amount", "30", "player", player.getId().toString(), "abilities", "haste"));

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertPermanentCount(playerA, "Goblin Token", 30);
        assertAbility(playerA, "Goblin Token", HasteAbility.getInstance(), true, 30);
        assertLife(playerB, 20);
    }

    @Test
    public void test_Tokens_ByTheRules() {
        addCard(Zone.BATTLEFIELD, playerA, "Impact Tremors", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Doubling Season", 1);

        runCode("tokens", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> use(game, player, false,
                "kind", "token", "token", "GoblinToken", "amount", "3", "player", player.getId().toString(), "react", "true"));
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertPermanentCount(playerA, "Goblin Token", 6);
        assertLife(playerB, 20 - 6);
    }

    @Test
    public void test_OwnTokenAndCopyAndLimits() {
        addCard(Zone.BATTLEFIELD, playerB, "Grizzly Bears", 1);

        runCode("all", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            String b = playerB.getId().toString();
            use(game, player, false, "kind", "token", "token", "", "name", "<b>Rat</b> King", "subtypes", "Rat", "colors", "B",
                    "power", "4", "toughness", "5", "abilities", "flying,trample", "amount", "2", "player", b);
            use(game, player, false, "kind", "copy", "permanent", find(game, "Grizzly Bears"), "amount", "3", "player", b);
            // refused: too many, a class outside of the tokens, a card in a normal game
            use(game, player, false, "kind", "token", "token", "GoblinToken", "amount", "501", "player", b);
            use(game, player, false, "kind", "token", "token", "../Zombie", "amount", "1", "player", b);
            use(game, player, false, "kind", "card", "card", "Hill Giant", "amount", "1", "player", b);
        });

        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertPermanentCount(playerB, "bRatb King", 2);
        assertPowerToughness(playerB, "bRatb King", 4, 5);
        assertPermanentCount(playerB, "Grizzly Bears", 4);
        assertPermanentCount(playerB, "Goblin Token", 0);
        assertPermanentCount(playerB, "Hill Giant", 0);
    }

    @Test
    public void test_Counters() {
        addCard(Zone.BATTLEFIELD, playerB, "Ygra, Eater of All", 1); // 6/6

        runCode("counters", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            String ygra = find(game, "Ygra, Eater of All");
            use(game, player, false, "kind", "counter", "permanent", ygra, "counter", "+1/+1", "amount", "2000000");
            use(game, player, false, "kind", "counter", "permanent", ygra, "counter", "+1/+1", "amount", "10", "react", "true");
            use(game, player, false, "kind", "counter", "permanent", ygra, "counter", "+1/+1", "amount", "100000000");
        });

        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertCounterCount(playerB, "Ygra, Eater of All", CounterType.P1P1, 2000010);
        assertPowerToughness(playerB, "Ygra, Eater of All", 2000016, 2000016);
    }

    @Test
    public void test_Cards_TestMode() {
        addCard(Zone.BATTLEFIELD, playerB, "Impact Tremors", 1);

        runCode("cards", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            use(game, player, true, "kind", "card", "card", "Hill Giant", "amount", "2", "player", playerB.getId().toString());
            use(game, player, true, "kind", "card", "card", "Grizzly Bears", "amount", "3", "player", playerB.getId().toString(), "react", "true");
            use(game, player, true, "kind", "card", "card", "Lightning Bolt", "amount", "1", "player", playerB.getId().toString());
        });
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        setStopAt(1, PhaseStep.POSTCOMBAT_MAIN);
        execute();

        assertPermanentCount(playerB, "Hill Giant", 2);
        assertPermanentCount(playerB, "Grizzly Bears", 3);
        assertPermanentCount(playerB, "Lightning Bolt", 0);
        assertLife(playerA, 20 - 3);
    }

    @Test
    public void test_YgraSeesSacrificedTokens() {
        // the real rules still work with tokens made by the tool: they are Food, two counters for each that dies
        addCard(Zone.BATTLEFIELD, playerA, "Ygra, Eater of All", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Goblin Bombardment", 1); // Sacrifice a creature: 1 damage to any target

        runCode("tokens", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> use(game, player, false,
                "kind", "token", "token", "GoblinToken", "amount", "2", "player", player.getId().toString()));
        activateAbility(1, PhaseStep.POSTCOMBAT_MAIN, playerA, "Sacrifice a creature", playerB);
        setChoice(playerA, "Goblin Token");

        setStopAt(1, PhaseStep.END_TURN);
        execute();

        assertPermanentCount(playerA, "Goblin Token", 1);
        assertCounterCount(playerA, "Ygra, Eater of All", CounterType.P1P1, 2);
    }
}
