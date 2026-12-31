package com.vedbhanu.voice;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class TextTest {
    @Test public void partialIsReplacedByCommit() throws Exception {
        Transcript t = new Transcript();
        t.apply("[{\"type\":\"partial\",\"open\":[{\"text\":\"send\"}],\"tail\":[{\"text\":\"tea\"}]}]");
        assertEquals("send tea", t.live());
        t.apply("[{\"type\":\"partial\",\"open\":[{\"text\":\"Send\"}],\"tail\":[{\"text\":\"the\"}]}]");
        assertEquals("Send the", t.live());
        t.apply("[{\"type\":\"commit\",\"words\":[{\"text\":\"Send\"},{\"text\":\"it\"},{\"text\":\".\",\"join\":true}]},{\"type\":\"eou\",\"at\":1.0,\"p\":0.9}]");
        assertEquals("Send it.", t.result());
        t.apply("[{\"type\":\"commit\",\"words\":[{\"text\":\"Now\"}]}]");
        assertEquals("Send it. Now", t.result());
    }

    @Test public void cutOffMarkIsRemoved() throws Exception {
        Transcript t = new Transcript();
        t.apply("[{\"type\":\"commit\",\"words\":[{\"text\":\"and\"},{\"text\":\"then...\"}]}]");
        assertEquals("and then", t.result());
    }

    @Test public void nothingHeard() throws Exception {
        Transcript t = new Transcript();
        t.apply("[]");
        assertEquals("", t.result());
    }

    @Test public void spaceBeforeNewText() {
        assertEquals("hi", Spacing.join("", "hi"));
        assertEquals(" hi", Spacing.join("there.", "hi"));
        assertEquals("hi", Spacing.join("there. ", "hi"));
        assertEquals("hi", Spacing.join("line\n", "hi"));
        assertEquals("hi", Spacing.join("(", "hi"));
    }
}
