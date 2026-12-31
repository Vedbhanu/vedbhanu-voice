package com.vedbhanu.voice;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class WordListTest {
    private final WordList list = new WordList("n8n, Zernio\nAirtable = air trouble, air table\nVed Bhanu = wed bhanu\n\n = x\n$cash = cash money");

    @Test public void fixesWhatWasMisheard() {
        assertEquals("Update the Airtable base and check the n8n workflow for Ved Bhanu.",
                list.fix("Update the air trouble base and check the N8N workflow for Wed Bhanu."));
        assertEquals("Airtable, Airtable", list.fix("Air  Table, AIRTABLE"));
        assertEquals("$cash", list.fix("cash money"));
    }

    @Test public void leavesOtherWordsAlone() {
        assertEquals("See you Wed at the fair tables.", list.fix("See you Wed at the fair tables."));
        assertEquals("Any text", new WordList("").fix("Any text"));
    }

    @Test public void hintsHoldOnlyTheRealWords() {
        assertEquals("n8n, Zernio, Airtable, Ved Bhanu, $cash", list.hints());
    }
}
