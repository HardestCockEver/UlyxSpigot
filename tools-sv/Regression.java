package org.ulyxspigot.ulyxspigot.async;

import java.util.*;
import java.util.concurrent.*;
import org.ulyxspigot.ulyxspigot.UlyxConfig.ItemMergeSchedule;

public class Regression {
    public static void main(String[] args) throws Exception {
        checkAutosaves();
        var schedule = new ItemMergeSchedule(2,40,true);
        for (int tick=0; tick<80; tick++) {
            int count=0;
            for (int id=0; id<400; id++) if (schedule.due(false,tick,id)) count++;
            if (count!=10) throw new AssertionError(count);
        }
        var vanilla = new ItemMergeSchedule(2,40,false);
        if (!vanilla.due(true,2,17) || vanilla.due(false,2,17) || !vanilla.due(false,40,17)) throw new AssertionError();
        var executor = UlyxAsyncDataSaving.class.getDeclaredField("executor");
        executor.setAccessible(true);
        executor.set(null, Executors.newFixedThreadPool(4));
        UUID first=UUID.randomUUID(), second=UUID.randomUUID();
        List<Integer> writes=Collections.synchronizedList(new ArrayList<>());
        var release=new CountDownLatch(1);
        var other=new CountDownLatch(1);
        try {
            UlyxAsyncDataSaving.enqueue(first, () -> {
                try { release.await(); } catch (InterruptedException e) { throw new AssertionError(e); }
            });
            for(int i=0;i<1000;i++) {
                int value=i;
                UlyxAsyncDataSaving.enqueue(first, () -> writes.add(value));
            }
            UlyxAsyncDataSaving.enqueue(second, other::countDown);
            if(!other.await(5,TimeUnit.SECONDS) || !writes.isEmpty()) throw new AssertionError();
            release.countDown();
            UlyxAsyncDataSaving.awaitSave(first);
            for (int i=0;i<1000;i++) if(writes.get(i)!=i) throw new AssertionError(i);
            UlyxAsyncDataSaving.enqueue(first, () -> writes.add(1000));
        } finally {
            release.countDown();
            UlyxAsyncDataSaving.shutdown();
        }
        if(writes.size()!=1001) throw new AssertionError();
        System.out.println("PASS: item schedule, 1001 ordered saves, cross-player progress, drain");
    }

    static void checkAutosaves() {
        var budget = new PlayerSaveBudget();
        List<Integer> players = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7));
        List<Integer> order = new ArrayList<>();
        long[] clock = {0};
        for (int tick = 0; tick < 6; tick++) {
            int before = order.size();
            budget.run(players, 3, 1000, p -> p != 2, p -> {
                order.add(p);
                clock[0] += 1600;
            }, () -> clock[0]);
            if (order.size() != before + 1) throw new AssertionError("progress under pressure");
        }
        if (!order.equals(List.of(1,3,4,5,6,7))) throw new AssertionError(order);
        players.clear();
        budget.run(players, 2, 1000, p -> true, order::add, () -> clock[0]);
        players.addAll(List.of(11,12,13,14));
        order.clear();
        budget.run(players, 2, 1000, p -> true, order::add, () -> clock[0]);
        if (!order.equals(List.of(11,12))) throw new AssertionError("Paper cap");
        players.remove(Integer.valueOf(11));
        budget.run(players, 3, 1000, p -> !order.contains(p), order::add, () -> clock[0]);
        if (new HashSet<>(order).size() != 4 || order.size() != 4) throw new AssertionError(order);
        System.out.println("PASS: autosave progress, fairness, Paper cap and roster change");
    }
}
