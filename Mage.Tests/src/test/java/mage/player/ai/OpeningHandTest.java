package mage.player.ai;

import mage.cards.Card;
import mage.cards.repository.CardRepository;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

import java.util.ArrayList;
import java.util.List;

public class OpeningHandTest extends CardTestPlayerBase {

    @Before
    public void startGame() {
        execute(); // card types need a game
    }

    private boolean isBad(boolean isFree, String... names) {
        return new OpeningHand(getCards(names), currentGame).isBad(isFree);
    }

    private List<Card> getCards(String... names) {
        List<Card> res = new ArrayList<>();
        for (String name : names) {
            res.add(CardRepository.instance.findCard(name).createCard());
        }
        return res;
    }

    @Test
    public void test_Keep() {
        Assert.assertFalse(isBad(true, "Forest", "Forest", "Forest", "Grizzly Bears", "Hill Giant", "Hill Giant", "Hill Giant"));
        Assert.assertFalse("mana rock is a land too", isBad(true, "Forest", "Forest", "Sol Ring", "Grizzly Bears", "Hill Giant", "Hill Giant", "Hill Giant"));
        Assert.assertFalse("2 lands are ok when next hand is smaller", isBad(false, "Forest", "Forest", "Grizzly Bears", "Grizzly Bears", "Hill Giant", "Hill Giant", "Hill Giant"));
    }

    @Test
    public void test_Change() {
        Assert.assertTrue("no lands", isBad(false, "Sol Ring", "Grizzly Bears", "Grizzly Bears", "Grizzly Bears", "Hill Giant", "Hill Giant", "Hill Giant"));
        Assert.assertTrue("too many lands", isBad(false, "Forest", "Forest", "Forest", "Forest", "Forest", "Forest", "Hill Giant"));
        Assert.assertTrue("2 lands for free", isBad(true, "Forest", "Forest", "Grizzly Bears", "Grizzly Bears", "Hill Giant", "Hill Giant", "Hill Giant"));
        Assert.assertTrue("wrong colors", isBad(true, "Island", "Island", "Island", "Grizzly Bears", "Hill Giant", "Hill Giant", "Hill Giant"));
    }

    @Test
    public void test_Bottom() {
        List<Card> cards = getCards("Forest", "Forest", "Forest", "Grizzly Bears", "Hill Giant", "Colossal Dreadmaw", "Hill Giant");
        Assert.assertEquals("lands are needed", cards.get(5).getId(), new OpeningHand(cards, currentGame).getWorst());
        cards = getCards("Forest", "Forest", "Forest", "Forest", "Forest", "Colossal Dreadmaw", "Hill Giant");
        Assert.assertEquals("too many lands", cards.get(0).getId(), new OpeningHand(cards, currentGame).getWorst());
    }
}
