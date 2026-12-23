import os
from app.priority_predictor import predict_priority as unified_predict_priority


class PriorityPredictor:
    def __init__(self):
        self.models_dir = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(__file__))), "models")
        self.onnx_path = os.path.join(self.models_dir, "priority_model.onnx")
        self.session = None

    def predict(self, text: str, category: str = "GENERAL_LEGAL_AID", is_sensitive: bool = False) -> dict:
        res = unified_predict_priority(text, category=category, is_sensitive=is_sensitive)
        priority_label = res["priority"]
        priority_names = {
            "LOW": "Standard Guidance",
            "MEDIUM": "Priority Review",
            "HIGH": "Urgent Intervention",
            "CRITICAL": "Urgent Intervention"
        }
        return {
            "priorityCode": priority_label,
            "priorityName": priority_names.get(priority_label, "Standard Guidance"),
            "priorityScore": int(res["priorityScore"]),
            "modelBased": res.get("modelBased", False)
        }


priority_predictor = PriorityPredictor()
