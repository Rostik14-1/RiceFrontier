package fields;

import org.junit.Test;

public class GameTest {
    @Test public void opening() throws Exception { Checks.opening(); }
    @Test public void building() throws Exception { Checks.building(); }
    @Test public void irrigation() throws Exception { Checks.irrigation(); }
    @Test public void invalidOrders() throws Exception { Checks.invalidOrders(); }
    @Test public void expansion() throws Exception { Checks.expansion(); }
    @Test public void births() { Checks.births(); }
    @Test public void preview() { Checks.preview(); }
    @Test public void terrain() { Checks.terrain(); }
    @Test public void opponent() { Checks.opponent(); }
    @Test public void endings() throws Exception { Checks.endings(); }
    @Test public void saves() throws Exception { Checks.saves(); }
    @Test public void badFiles() throws Exception { Checks.badFiles(); }
    @Test public void capacity() throws Exception { Checks.capacity(); }
}
