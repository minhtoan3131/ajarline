package vn.io.ajarline.evaluation.model;

/**
 * Which cases one run uses. TUNE and HOLDOUT never share a case.
 */
public enum DatasetSplit {

    /** Every case. */
    ALL,

    /** The cases that are not held out. Use it to choose values. */
    TUNE,

    /** The cases that are held out. Use it only to check the chosen values. */
    HOLDOUT
}
