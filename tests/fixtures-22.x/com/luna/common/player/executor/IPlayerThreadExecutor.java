package com.luna.common.player.executor;
public interface IPlayerThreadExecutor {
    void Z(Runnable work);
    default void remove(Runnable work) { }
}
