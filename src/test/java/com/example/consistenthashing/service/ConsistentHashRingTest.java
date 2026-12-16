package com.example.consistenthashing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.consistenthashing.config.ConsistentHashProperties;
import com.example.consistenthashing.service.ConsistentHashRing.ReplicaRouteResult;
import com.example.consistenthashing.service.ConsistentHashRing.RouteResult;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConsistentHashRingTest {

    private ConsistentHashRing ring;

    @BeforeEach
    void setUp() {
        ConsistentHashProperties props = new ConsistentHashProperties();
        props.setDefaultVirtualNodes(150);
        ring = new ConsistentHashRing(props);
    }

    @Test
    void xxh64MatchesReferenceVectors() {
        assertThat(HashFunctions.hash("")).isEqualTo(0xEF46DB3751D8E999L);
        assertThat(HashFunctions.hash("abc")).isEqualTo(0x44BC2CF5AD770999L);
        assertThat(HashFunctions.hash("Nobody inspects the spammish repetition"))
                .isEqualTo(0xFBCEA83C8A378BF1L);
    }

    @Test
    void routeOnEmptyRingThrowsEmptyRingException() {
        assertThatThrownBy(() -> ring.route("user:123"))
                .isInstanceOf(EmptyRingException.class);
    }

    @Test
    void addingDuplicateNodeThrowsConflict() {
        ring.addNode("node-a", 50);
        assertThatThrownBy(() -> ring.addNode("node-a", 50))
                .isInstanceOf(NodeAlreadyExistsException.class);
    }

    @Test
    void removingMissingNodeThrowsNotFound() {
        assertThatThrownBy(() -> ring.removeNode("missing"))
                .isInstanceOf(NodeNotFoundException.class);
    }

    @Test
    void routeIsDeterministicForSameKey() {
        ring.addNode("node-1", null);
        ring.addNode("node-2", null);
        ring.addNode("node-3", null);

        RouteResult first = ring.route("session:abc-999");
        RouteResult second = ring.route("session:abc-999");

        assertThat(first).isEqualTo(second);
        assertThat(first.nodeId()).isIn("node-1", "node-2", "node-3");
    }

    @Test
    void addingNodeMinimizesKeyMovement() {
        ring.addNode("node-1", 150);
        ring.addNode("node-2", 150);
        ring.addNode("node-3", 150);

        int totalKeys = 3000;
        Map<String, String> before = new HashMap<>();
        for (int i = 0; i < totalKeys; i++) {
            String key = "item-" + i;
            before.put(key, ring.route(key).nodeId());
        }

        ring.addNode("node-4", 150);

        int moved = 0;
        for (int i = 0; i < totalKeys; i++) {
            String key = "item-" + i;
            String afterNode = ring.route(key).nodeId();
            if (!afterNode.equals(before.get(key))) {
                moved++;
                assertThat(afterNode).isEqualTo("node-4");
            }
        }

        double movedFraction = (double) moved / totalKeys;
        assertThat(movedFraction).isBetween(0.15, 0.35);
    }

    @Test
    void removingNodeOnlyReassignsKeysFromRemovedNode() {
        ring.addNode("node-1", 150);
        ring.addNode("node-2", 150);
        ring.addNode("node-3", 150);

        int totalKeys = 1500;
        Map<String, String> before = new HashMap<>();
        for (int i = 0; i < totalKeys; i++) {
            String key = "k-" + i;
            before.put(key, ring.route(key).nodeId());
        }

        ring.removeNode("node-2");

        for (int i = 0; i < totalKeys; i++) {
            String key = "k-" + i;
            String previous = before.get(key);
            String current = ring.route(key).nodeId();
            if (!"node-2".equals(previous)) {
                assertThat(current).isEqualTo(previous);
            } else {
                assertThat(current).isIn("node-1", "node-3");
            }
        }
    }

    @Test
    void routeReplicasReturnsDistinctPhysicalNodes() {
        ring.addNode("node-1", 100);
        ring.addNode("node-2", 100);
        ring.addNode("node-3", 100);

        ReplicaRouteResult result = ring.routeReplicas("order:42", 3);
        assertThat(result.nodes()).hasSize(3).doesNotHaveDuplicates();

        ReplicaRouteResult capped = ring.routeReplicas("order:42", 10);
        assertThat(capped.nodes()).hasSize(3).doesNotHaveDuplicates();
    }
}
