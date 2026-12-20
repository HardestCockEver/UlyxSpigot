package org.ulyxspigot.ulyxspigot.async;

import java.util.*;
import java.util.concurrent.*;
import org.ulyxspigot.ulyxspigot.UlyxConfig.ItemMergeSchedule;

public class Regression {
    public static void main(String[] args) throws Exception {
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
}
