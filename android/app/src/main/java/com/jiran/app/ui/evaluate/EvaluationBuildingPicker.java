package com.jiran.app.ui.evaluate;

import com.jiran.app.data.AreaSource;
import com.jiran.app.data.UnitEvaluationSource;
import com.jiran.app.ui.listing.BuildingPickerDialog;

/** The Post a listing building picker with the areas of the Evaluation source. */
public class EvaluationBuildingPicker extends BuildingPickerDialog {
    @Override protected AreaSource createAreaSource() { return UnitEvaluationSource.repository().areas(); }
}
