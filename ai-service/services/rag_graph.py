from typing import TypedDict, List, Dict, Any, Optional

from langgraph.graph import StateGraph, END
from google import genai
from google.genai import types

from config import settings
from services.tools.retrieval_tool import retrieve_context
from services.tools.summarizer_tool import summarize_workspace
from services.tools.edit_tool import edit_document

client = genai.Client(api_key=settings.gemini_api_key)

RETRIEVE_TOOL = types.FunctionDeclaration(
    name="retrieve_context",
    description=(
        "Search this workspace's indexed documents to ANSWER a question by reading "
        "existing content (specific facts, data, explanations). Call this only for "
        "read-only questions about what a document says. Do NOT call this if the user "
        "wants the document's content changed, edited, fixed, or rewritten — use "
        "edit_document for that instead. Do NOT call this for greetings, small talk, "
        "or general questions unrelated to any document (e.g. 'hello', 'what is 2+2')."
    ),
    parameters=types.Schema(type="OBJECT", properties={}),
)

SUMMARIZE_TOOL = types.FunctionDeclaration(
    name="summarize_workspace",
    description=(
        "Produce a high-level summary or overview of ALL documents in this workspace. "
        "Call this when the user asks to summarize, recap, or give an overview of the "
        "workspace's documents as a whole, rather than asking a specific fact-based "
        "question. Do NOT call this for specific questions answerable by retrieving a "
        "few relevant chunks, and do NOT call this for greetings or unrelated small talk."
    ),
    parameters=types.Schema(type="OBJECT", properties={}),
)

EDIT_TOOL = types.FunctionDeclaration(
    name="edit_document",
    description=(
        "Modify a document's content and save the result as a new file version. "
        "ALWAYS call this — never retrieve_context — whenever the user's wording "
        "contains an instruction verb like 'fix', 'edit', 'update', 'change', "
        "'correct', 'rewrite', 'revise', 'shorten', or 'make it more [formal/concise/"
        "etc.]' directed at a document (e.g. 'fix the typo in X', 'rewrite X to be "
        "more formal', 'shorten the intro of X'). This is a write action, not a "
        "read action — do not confuse it with retrieve_context, which only answers "
        "questions and cannot change anything."
    ),
    parameters=types.Schema(type="OBJECT", properties={}),
)

AGENT_TOOL = types.Tool(function_declarations=[RETRIEVE_TOOL, SUMMARIZE_TOOL, EDIT_TOOL])


class RagState(TypedDict):
    question: str
    workspace_id: str
    tool_calls_made: List[str]
    retrieved_chunks: List[Dict[str, Any]]
    summary_result: Dict[str, Any]
    edit_result: Optional[Dict[str, Any]]
    answer: str
    sources: List[Dict[str, Any]]


def agent_node(state: RagState) -> RagState:
    state.setdefault("tool_calls_made", [])
    try:
        resp = client.models.generate_content(
            model="gemini-3.6-flash",
            contents=state["question"],
            config=types.GenerateContentConfig(
                tools=[AGENT_TOOL],
                tool_config=types.ToolConfig(
                    function_calling_config=types.FunctionCallingConfig(mode="AUTO")
                ),
            ),
        )
    except Exception as e:
        raise RuntimeError(f"Gemini agent decision failed: {e}") from e

    call_names = {fc.name for fc in (resp.function_calls or [])}
    if "edit_document" in call_names:
        state["tool_calls_made"] = ["edit"]
    elif "summarize_workspace" in call_names:
        state["tool_calls_made"] = ["summarize"]
    elif "retrieve_context" in call_names:
        state["tool_calls_made"] = ["retrieve"]
    return state


def route_after_agent(state: RagState) -> str:
    calls = state.get("tool_calls_made", [])
    if "edit" in calls:
        return "edit"
    if "summarize" in calls:
        return "summarize"
    if "retrieve" in calls:
        return "retrieve"
    return "generate"


def retrieve_node(state: RagState) -> RagState:
    state["retrieved_chunks"] = retrieve_context(state["question"], state["workspace_id"])
    return state


def summarize_node(state: RagState) -> RagState:
    state["summary_result"] = summarize_workspace(state["question"], state["workspace_id"])
    return state


def edit_node(state: RagState) -> RagState:
    state["edit_result"] = edit_document(state["question"], state["workspace_id"])
    return state


def generate_node(state: RagState) -> RagState:
    calls = state.get("tool_calls_made", [])

    if "edit" in calls:
        edit_result = state.get("edit_result")
        if not edit_result:
            state["answer"] = "I couldn't find a document in this workspace matching that edit request."
            state["sources"] = []
        else:
            state["answer"] = (
                f"{edit_result['change_summary']} A new version has been saved "
                f"(file_id: {edit_result['new_file_id']}) and is being re-indexed."
            )
            state["sources"] = [{
                "file_id": edit_result["new_file_id"],
                "chunk_index": 0,
                "text": edit_result["change_summary"],
            }]
        return state

    if "summarize" in calls:
        summary_result = state.get("summary_result") or {}
        summary = summary_result.get("summary", "")
        if not summary:
            state["answer"] = "There is nothing to summarize in this workspace yet."
            state["sources"] = []
        else:
            state["answer"] = summary
            state["sources"] = summary_result.get("sources", [])
        return state

    chunks = state.get("retrieved_chunks", [])
    retrieval_attempted = "retrieve" in calls

    if retrieval_attempted and not chunks:
        state["answer"] = "No relevant context was found in this workspace to answer the question."
        state["sources"] = []
        return state

    if chunks:
        context = "\n\n".join(f"[{i}] {c['text']}" for i, c in enumerate(chunks))
        prompt = (
            "Answer the question using only the context below. "
            "If the context doesn't contain the answer, say so.\n\n"
            f"Context:\n{context}\n\nQuestion: {state['question']}"
        )
    else:
        prompt = state["question"]

    try:
        resp = client.models.generate_content(
            model="gemini-3.6-flash",
            contents=prompt,
        )
        state["answer"] = resp.text
    except Exception as e:
        raise RuntimeError(f"Gemini generation failed: {e}") from e

    state["sources"] = chunks
    return state


graph_builder = StateGraph(RagState)
graph_builder.add_node("agent", agent_node)
graph_builder.add_node("retrieve", retrieve_node)
graph_builder.add_node("summarize", summarize_node)
graph_builder.add_node("edit", edit_node)
graph_builder.add_node("generate", generate_node)
graph_builder.set_entry_point("agent")
graph_builder.add_conditional_edges(
    "agent",
    route_after_agent,
    {"retrieve": "retrieve", "summarize": "summarize", "edit": "edit", "generate": "generate"},
)
graph_builder.add_edge("retrieve", "generate")
graph_builder.add_edge("summarize", "generate")
graph_builder.add_edge("edit", "generate")
graph_builder.add_edge("generate", END)

rag_graph = graph_builder.compile()