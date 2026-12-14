import { type Entity } from "cesium";

import { type Trajectory } from "../model/Trajectory";

/**
 * A collection of trajectories paired with the Cesium entities that show them in the 3D view. Offers lookups in both
 * directions.
 *
 * Is guaranteed to pair each trajectory with exactly one entity, and each entity with exactly one trajectory.
 */
export class TrajectoryEntityPairs {
  private readonly trajectoriesToEntities = new Map<Trajectory, Entity>();
  private readonly entitiesToTrajectories = new Map<Entity, Trajectory>();

  /**
   * Construct a TrajectoryEntityPairs.
   *
   * @param pairs The trajectories, each paired with its entity. Must not contain a trajectory or entity in two or more
   *              pairs.
   * @throws {Error} If a trajectory or entity appears in two or more pairs.
   */
  constructor(pairs: Array<[Trajectory, Entity]>) {
    for (const pair of pairs) {
      const trajectory = pair[0];
      const entity = pair[1];

      if (this.trajectoriesToEntities.has(trajectory)) {
        throw new Error(
          "pairs must not contain a trajectory in two or more pairs!",
        );
      }
      if (this.entitiesToTrajectories.has(entity)) {
        throw new Error(
          "pairs must not contain an entity in two or more pairs!",
        );
      }

      this.trajectoriesToEntities.set(trajectory, entity);
      this.entitiesToTrajectories.set(entity, trajectory);
    }
  }

  /**
   * The entities, in the order of the pairs passed to the constructor.
   */
  entities(): Array<Entity> {
    return [...this.trajectoriesToEntities.values()];
  }

  /**
   * Get the entity paired with a trajectory.
   *
   * @param trajectory The trajectory.
   * @throws {Error} If trajectory isn't paired with an entity.
   */
  entityFor(trajectory: Trajectory): Entity {
    const entity = this.trajectoriesToEntities.get(trajectory);
    if (entity === undefined) {
      throw new Error("trajectory isn't paired with an entity!");
    }
    return entity;
  }

  /**
   * Get the trajectory paired with an entity. If entity isn't paired with a trajectory (including if it's undefined),
   * return undefined.
   *
   * @param entity The entity.
   */
  trajectoryFor(entity: Entity | undefined): Trajectory | undefined {
    return entity === undefined
      ? undefined
      : this.entitiesToTrajectories.get(entity);
  }
}
